package dev.thephonemod.chat;

import dev.thephonemod.ThePhoneMod;
import dev.thephonemod.compat.Compat;
import dev.thephonemod.media.Images;
import dev.thephonemod.media.Photos;
import dev.thephonemod.video.Clip;
import dev.thephonemod.video.Mp4;
import dev.thephonemod.video.Sound;
import dev.thephonemod.video.SoundPlayer;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.Map.Entry;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Consumer;
import java.util.function.IntConsumer;
import net.minecraft.client.Minecraft;

public final class ChatVideos {
    private static final DateTimeFormatter NAME = DateTimeFormatter.ofPattern("yyyy-MM-dd_HH.mm.ss");
    private static final ExecutorService work = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "The Phone Mod chat video");
        t.setDaemon(true);
        return t;
    });
    private static final ExecutorService exports = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "The Phone Mod video export");
        t.setDaemon(true);
        return t;
    });
    private static final ExecutorService sends = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "The Phone Mod video send");
        t.setDaemon(true);
        return t;
    });
    public static volatile Path lastSaved;
    public static volatile long lastSaveMs;
    public static volatile long lastPrepareMs;
    public static volatile String lastChatFile = "";
    public static volatile Mp4.ChatVideo lastChatVideo;
    private static final Map<String, Images.LiveTexture> thumbs = new LinkedHashMap<>(16, 0.75F, true);
    private static final Map<String, Boolean> thumbFailed = new HashMap<>();
    private static int texCounter;
    private static Player playing;

    private ChatVideos() {
    }

    public static void saveRemux(byte[] mp4, short[] pcm, Consumer<Path> done, Consumer<String> failed) {
        exports.execute(() -> {
            try {
                long t0 = System.currentTimeMillis();
                Path f = writeSaved(Mp4.remuxWithPcm(mp4, pcm));
                lastSaveMs = System.currentTimeMillis() - t0;
                Minecraft.getInstance().execute(() -> done.accept(f));
            } catch (Throwable e) {
                ThePhoneMod.LOG.warn("The Phone Mod: couldn't save a video", e);
                Minecraft.getInstance().execute(() -> failed.accept("Couldn't save the video"));
            }
        });
    }

    public static Path videosDir() {
        return Photos.dir().resolve("videos");
    }

    public static boolean isVideoFile(String rel) {
        return rel != null && rel.toLowerCase(Locale.ROOT).endsWith(".mp4");
    }

    public static void saveMp4(List<int[]> frames, short[] pcm, Consumer<Path> done, Consumer<String> failed) {
        work.execute(() -> {
            try {
                byte[] mp4 = Mp4.withPcm(frames, pcm);
                Path f = writeSaved(mp4);
                Minecraft.getInstance().execute(() -> done.accept(f));
            } catch (Throwable e) {
                ThePhoneMod.LOG.warn("The Phone Mod: couldn't save a video", e);
                Minecraft.getInstance().execute(() -> failed.accept("Couldn't save the video"));
            }
        });
    }

    public static void saveMp4(Clip clip, short[] pcm, IntConsumer progress, Consumer<Path> done, Consumer<String> failed) {
        exports.execute(() -> {
            try {
                long t0 = System.currentTimeMillis();
                byte[] mp4 = Mp4.withPcm(clip, pcm, progress == null ? null : (d, t) -> {
                    int pc = (int)(d * 100L / Math.max(1, t));
                    Minecraft.getInstance().execute(() -> progress.accept(pc));
                    return true;
                });
                Path f = writeSaved(mp4);
                lastSaveMs = System.currentTimeMillis() - t0;
                Minecraft.getInstance().execute(() -> done.accept(f));
            } catch (Throwable e) {
                ThePhoneMod.LOG.warn("The Phone Mod: couldn't save a video", e);
                Minecraft.getInstance().execute(() -> failed.accept("Couldn't save the video"));
            }
        });
    }

    public static void saveChatVideo(String rel, Consumer<Path> done, Consumer<String> failed) {
        work.execute(() -> {
            try {
                byte[] bytes = Files.readAllBytes(Photos.resolve(rel));
                Sound s = Mp4.soundOf(bytes);
                byte[] out;
                if (s != null && s.hasTrack()) {
                    Clip c = Mp4.decodeChecked(bytes);
                    out = Mp4.withPcm(c.frames, s.pcm);
                } else {
                    out = bytes;
                }

                Path f = writeSaved(out);
                Minecraft.getInstance().execute(() -> done.accept(f));
            } catch (Throwable e) {
                ThePhoneMod.LOG.warn("The Phone Mod: couldn't save a chat video", e);
                Minecraft.getInstance().execute(() -> failed.accept("Couldn't save the video"));
            }
        });
    }

    private static Path writeSaved(byte[] mp4) throws IOException {
        Path dir = videosDir();
        Files.createDirectories(dir);
        String base = "PL_" + LocalDateTime.now().format(NAME);
        Path f = dir.resolve(base + ".mp4");

        for (int i = 2; Files.exists(f); i++) {
            f = dir.resolve(base + "_" + i + ".mp4");
        }

        Files.write(f, mp4, StandardOpenOption.CREATE_NEW);
        Photos.refresh();
        lastSaved = f;
        return f;
    }

    public static void prepare(List<int[]> frames, Sound sound, Consumer<Ready> done, Consumer<String> failed) {
        work.execute(() -> {
            try {
                Mp4.ChatVideo v = Mp4.forChat(frames, sound, 524288);
                String rel = store(v.bytes());
                lastChatVideo = v;
                lastChatFile = rel;
                Ready r = new Ready(rel, Rich.videoText(v.seconds()), v);
                Minecraft.getInstance().execute(() -> done.accept(r));
            } catch (Throwable e) {
                ThePhoneMod.LOG.warn("The Phone Mod: couldn't make a video for a chat", e);
                Minecraft.getInstance().execute(() -> failed.accept("That video is too detailed to send. Try trimming it."));
            }
        });
    }

    public static void prepare(Clip clip, Sound sound, Consumer<Ready> done, Consumer<String> failed) {
        sends.execute(() -> {
            try {
                long t0 = System.currentTimeMillis();
                Mp4.ChatVideo v = Mp4.forChat(clip, sound, 524288);
                lastPrepareMs = System.currentTimeMillis() - t0;
                String rel = store(v.bytes());
                lastChatVideo = v;
                lastChatFile = rel;
                Ready r = new Ready(rel, Rich.videoText(v.seconds()), v);
                Minecraft.getInstance().execute(() -> done.accept(r));
            } catch (Throwable e) {
                ThePhoneMod.LOG.warn("The Phone Mod: couldn't make a video for a chat", e);
                Minecraft.getInstance().execute(() -> failed.accept("That video is too detailed to send. Try trimming it."));
            }
        });
    }

    public static String store(byte[] mp4) throws IOException {
        Path d = Photos.dir().resolve("chat");
        Files.createDirectories(d);
        String rel = "chat/" + UUID.randomUUID().toString().replace("-", "") + ".mp4";
        Files.write(Photos.resolve(rel), mp4, StandardOpenOption.CREATE_NEW);
        return rel;
    }

    public static String saveReceived(byte[] mp4) {
        if (Mp4.looksLikeMp4(mp4) && mp4.length <= 524288) {
            try {
                return store(mp4);
            } catch (IOException e) {
                ThePhoneMod.LOG.warn("Ignored a received video: {}", e.getMessage());
                return "";
            }
        } else {
            return "";
        }
    }

    public static byte[] forSending(String rel) throws IOException {
        byte[] b = Files.readAllBytes(Photos.resolve(rel));
        if (b.length > 524288) {
            throw new IOException("video too big to send");
        } else {
            return b;
        }
    }

    public static Images.LiveTexture thumb(String rel) {
        Images.LiveTexture t = thumbs.get(rel);
        if (t != null) {
            return t.prepare() ? t : null;
        }

        if (thumbFailed.containsKey(rel)) {
            return null;
        }

        Images.LiveTexture tex = new Images.LiveTexture("chatvideo/t" + texCounter++, true);
        thumbs.put(rel, tex);

        while (thumbs.size() > 24) {
            Iterator<Entry<String, Images.LiveTexture>> it = thumbs.entrySet().iterator();
            it.next().getValue().clear();
            it.remove();
        }

        work.execute(() -> {
            try {
                tex.setArgb(Mp4.firstFrame(Files.readAllBytes(Photos.resolve(rel))), 144, 256);
            } catch (Throwable e) {
                Minecraft.getInstance().execute(() -> thumbFailed.put(rel, true));
            }
        });
        return null;
    }

    public static boolean thumbFailed(String rel) {
        return thumbFailed.containsKey(rel);
    }

    public static Player play(String rel) {
        stop();
        Player p = new Player(rel);
        playing = p;
        work.execute(() -> {
            try {
                byte[] b = Files.readAllBytes(Photos.resolve(rel));
                Clip c = Mp4.decodeChecked(b);
                Sound s = Mp4.soundOf(b);
                if (s == null) {
                    try {
                        Clip withTrack = Clip.fromFile(Photos.resolve(rel));
                        s = withTrack.sound;
                    } catch (Exception ignored) {
                    }
                }

                p.sound = s;
                p.frames = c.frames;
            } catch (Throwable e) {
                ThePhoneMod.LOG.info("The Phone Mod: couldn't play a chat video: {}", e.toString());
                p.failed = true;
            }
        });
        return p;
    }

    public static Player playSaved(String rel) {
        stop();
        Player p = new Player(rel);
        playing = p;
        work.execute(() -> {
            try {
                Clip c = Clip.fromFile(Photos.resolve(rel), Clip.BIG);
                p.w = c.w;
                p.h = c.h;
                p.fps = c.fps;
                p.clip = c;
                p.sound = c.sound;
                p.frames = c.frames;
            } catch (Throwable e) {
                ThePhoneMod.LOG.info("The Phone Mod: couldn't play {}: {}", rel, e.toString());
                p.failed = true;
            }
        });
        return p;
    }

    public static void stop() {
        if (playing != null) {
            playing.texture.clear();
            playing = null;
        }

        SoundPlayer.stop();
    }

    public static void showInFolder(Path file) {
        Compat.openUrl(file.getParent().toUri().toString());
    }

    public static void open(Path file) {
        Compat.openUrl(file.toUri().toString());
    }

    public static final class Player {
        public final String file;
        public final Images.LiveTexture texture = new Images.LiveTexture("chatvideo/play", true);
        public volatile List<int[]> frames;
        public volatile Sound sound;
        public volatile boolean failed;
        public volatile Clip clip;
        public volatile int w = 144;
        public volatile int h = 256;
        volatile int fps = 12;
        public boolean paused;
        private int shown = -1;
        private long startedAt;

        Player(String file) {
            this.file = file;
        }

        public boolean prepare(boolean muted) {
            List<int[]> f = this.frames;
            if (f != null && !f.isEmpty()) {
                long now = System.currentTimeMillis();
                if (this.startedAt == 0L) {
                    this.startedAt = now;
                }

                if (this.paused) {
                    this.startedAt = now - Math.max(0, this.shown) * 1000L / this.fps;
                }

                int i = (int)((now - this.startedAt) * this.fps / 1000L % f.size());
                Sound snd = this.sound;
                if (snd != null && !muted) {
                    long len = f.size() * 1000L / this.fps;
                    SoundPlayer.drive(
                        this,
                        snd,
                        this.paused ? Math.max(0, this.shown) * 1000L / this.fps : (now - this.startedAt) % len,
                        len,
                        !this.paused,
                        SoundPlayer.masterVolume()
                    );
                }

                if (i != this.shown) {
                    this.shown = i;
                    this.texture.setArgb((int[])f.get(i).clone(), this.w, this.h);
                }

                return this.texture.prepare();
            } else {
                return false;
            }
        }

        public float progress() {
            List<int[]> f = this.frames;
            return f != null && !f.isEmpty() ? (float)Math.max(0, this.shown) / f.size() : 0.0F;
        }

        public float seconds() {
            List<int[]> f = this.frames;
            return f == null ? 0.0F : f.size() / (float)this.fps;
        }
    }

    public record Ready(String file, String text, Mp4.ChatVideo video) {
    }
}
