package dev.thephonemod.net;

import dev.thephonemod.Config;
import dev.thephonemod.ThePhoneMod;
import dev.thephonemod.call.CallManager;
import dev.thephonemod.chat.ChatVideos;
import dev.thephonemod.media.Images;
import dev.thephonemod.proto.Mp4Check;
import dev.thephonemod.proto.Proto;
import dev.thephonemod.video.Clip;
import dev.thephonemod.video.Mp4;
import dev.thephonemod.video.Sound;
import dev.thephonemod.video.SoundPlayer;
import dev.thephonemod.video.VideoStream;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import java.util.UUID;
import java.util.Map.Entry;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import javax.imageio.ImageIO;
import net.minecraft.client.Minecraft;

public final class Mine {
    public static final List<Post> feed = new ArrayList<>();
    public static boolean loading;
    public static boolean more;
    public static boolean loaded;
    public static UUID feedAuthor = Proto.NO_ONE;
    public static volatile String posting = "";
    public static volatile String postError = "";
    public static long lastPosted;
    private static volatile boolean bigOffered;
    public static volatile boolean debugForceSmall;
    public static volatile int bigMaxBytes;
    public static volatile int bigMaxSeconds;
    public static volatile long lastEncodeMs;
    public static volatile long lastEncodeBytes;
    public static volatile long lastUploadMs;
    public static volatile long lastSoundBytes;
    public static volatile int uploadPercent = -1;
    public static volatile int encodePercent = -1;
    public static volatile int uploadChunks;
    public static volatile int maxInFlight;
    public static volatile String lastPostKind = "";
    private static final ExecutorService work = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "The Phone Mod Mine video");
        t.setDaemon(true);
        return t;
    });
    private static final ExecutorService exports = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "The Phone Mod Mine export");
        t.setDaemon(true);
        return t;
    });
    private static final ExecutorService posts = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "The Phone Mod Mine post");
        t.setDaemon(true);
        return t;
    });
    private static final Map<Long, Playing> players = new LinkedHashMap<Long, Playing>(8, 0.75F, true) {
        @Override
        protected boolean removeEldestEntry(Entry<Long, Playing> e) {
            if (this.size() > 3) {
                e.getValue().release();
                return true;
            } else {
                return false;
            }
        }
    };
    private static volatile Upload upload;
    private static volatile boolean encoding;
    private static volatile boolean cancelEncode;

    private Mine() {
    }

    public static boolean bigOffered() {
        return bigOffered && !debugForceSmall;
    }

    public static void onServices(int maxBytes, int maxSeconds) {
        bigMaxBytes = maxBytes;
        bigMaxSeconds = maxSeconds;
        bigOffered = maxBytes >= 1000000 && maxSeconds > 20;
        if (bigOffered) {
            ThePhoneMod.relay.send((byte)-20, new byte[0]);
        }
    }

    public static void onRelayLost() {
        bigOffered = false;
        Upload u = upload;
        if (u != null) {
            u.fail("Lost the connection to the relay while uploading. Try posting again.");
        } else if (!encoding && !posting.isEmpty()) {
            finishPosting("Lost the connection to the relay. Try posting again.");
        }
    }

    public static void refresh() {
        feed.clear();
        loaded = false;
        more = false;
        loadMore();
    }

    public static void showAuthor(UUID who) {
        feedAuthor = who;
        refresh();
    }

    private static long askedAt;

    public static void loadMore() {
        if ((!loading || System.currentTimeMillis() - askedAt > 10000L) && ThePhoneMod.relay.online()) {
            loading = true;
            askedAt = System.currentTimeMillis();
            long before = feed.isEmpty() ? 0L : feed.get(feed.size() - 1).id;
            ThePhoneMod.relay.send((byte)59, Proto.w().l(before).i(10).u(feedAuthor).done());
        }
    }

    public static void onFeed(Proto.Reader r) throws IOException {
        int n = r.i();
        List<Post> got = new ArrayList<>();

        for (int i = 0; i < n; i++) {
            got.add(new Post(r.l(), r.u(), r.s(), r.s(), r.l(), r.i(), r.z(), r.i(), r.b()));
        }

        boolean m = r.z();
        Minecraft.getInstance().execute(() -> {
            for (Post p : got) {
                if (find(p.id) == null) {
                    feed.add(p);
                }
            }

            more = m;
            loading = false;
            loaded = true;
        });
    }

    public static Post find(long id) {
        for (Post p : feed) {
            if (p.id == id) {
                return p;
            }
        }

        return null;
    }

    public static Images.LiveTexture thumb(Post p) {
        if (p.thumb == null && p.thumbJpeg.length > 0) {
            p.thumb = new Images.LiveTexture("mine/t" + p.id, true);
            Images.LiveTexture t = p.thumb;
            work.execute(() -> {
                try {
                    t.set(ImageIO.read(new ByteArrayInputStream(p.thumbJpeg)));
                } catch (Exception ignored) {
                }
            });
        }

        return p.thumb;
    }

    public static void like(Post p) {
        p.liked = !p.liked;
        p.likes = p.likes + (p.liked ? 1 : -1);
        ThePhoneMod.relay.send((byte)61, Proto.w().l(p.id).z(p.liked).done());
    }

    public static void onLikes(long id, int likes, boolean mine) {
        Post p = find(id);
        if (p != null) {
            p.likes = likes;
            p.liked = mine;
        }
    }

    public static void delete(Post p) {
        ThePhoneMod.relay.send((byte)62, Proto.w().l(p.id).done());
    }

    public static void onDeleted(long id) {
        feed.removeIf(p -> p.id == id);
        Playing pl;
        synchronized (players) {
            pl = players.remove(id);
        }

        if (pl != null) {
            pl.release();
        }
    }

    public static Playing player(long id) {
        boolean ask = false;
        int from = 0;
        long now = System.currentTimeMillis();
        Playing p;
        synchronized (players) {
            p = players.get(id);
            if (p == null) {
                p = new Playing(id);
                players.put(id, p);
                Post post = find(id);
                if (post != null) {
                    post.views++;
                }

                ask = true;
            } else if (!p.ready() && !p.failed && ThePhoneMod.relay.online() && now - Math.max(p.lastPart, p.askedAt) > (p.parts ? 4000 : 10000)) {
                ask = true;
                from = p.received;
            }

            if (ask) {
                p.askedAt = now;
            }
        }

        if (ask) {
            ThePhoneMod.relay.send((byte)60, from > 0 ? Proto.w().l(id).i(from).done() : Proto.w().l(id).done());
        }

        return p;
    }

    private static Playing playing(long id) {
        synchronized (players) {
            for (Entry<Long, Playing> e : players.entrySet()) {
                if (e.getKey() == id) {
                    return e.getValue();
                }
            }

            return null;
        }
    }

    public static void onVideo(long id, byte[] mp4, byte[] soundBytes) {
        Playing p = playing(id);
        if (p != null) {
            p.lastPart = System.currentTimeMillis();
            if (mp4.length == 0) {
                p.failed = true;
            } else {
                start(p, mp4, soundBytes);
            }
        }
    }

    public static void onVideoPart(Proto.Reader r) throws IOException {
        long id = r.l();
        int total = r.i();
        int snd = r.i();
        int off = r.i();
        byte[] b = r.b();
        Playing p = playing(id);
        if (p != null && !p.ready()) {
            if (total > 0 && total <= 6500000 && snd >= 0 && snd < total && off >= 0 && b.length <= total - off) {
                byte[] whole;
                synchronized (p) {
                    if (p.buf == null || p.buf.length != total) {
                        p.buf = new byte[total];
                        p.received = 0;
                    }

                    p.parts = true;
                    p.total = total;
                    p.soundBytes = snd;
                    p.lastPart = System.currentTimeMillis();
                    if (off > p.received) {
                        return;
                    }

                    System.arraycopy(b, 0, p.buf, off, b.length);
                    p.received = Math.max(p.received, off + b.length);
                    if (p.received < total) {
                        return;
                    }

                    whole = p.buf;
                    p.buf = null;
                }

                start(p, Arrays.copyOfRange(whole, 0, total - snd), Arrays.copyOfRange(whole, total - snd, total));
            } else {
                p.failed = true;
            }
        }
    }

    private static void start(Playing target, byte[] mp4, byte[] soundBytes) {
        work.execute(() -> {
            try {
                if (soundBytes.length > 0) {
                    try {
                        target.sound = Sound.decode(soundBytes, true);
                    } catch (Exception e) {
                        ThePhoneMod.LOG.info("The Phone Mod: a Mine video's sound couldn't be read: {}", e.toString());
                    }
                }

                target.stream = VideoStream.open(mp4);
            } catch (Exception e) {
                target.failed = true;
            }
        });
    }

    public static void clipOf(Playing pl, Consumer<Clip> done, Consumer<String> failed) {
        clipOf(pl, false, done, failed);
    }

    public static void saveOf(Playing pl, Consumer<Path> done, Consumer<String> failed) {
        byte[] mp4 = pl.mp4();
        Sound snd = pl.sound;
        if (mp4 == null) {
            clipOf(pl, false, c -> ChatVideos.saveMp4(c, c.sound == null ? null : c.sound.pcm, null, done, failed), failed);
        } else {
            ChatVideos.saveRemux(mp4, snd == null ? null : snd.pcm, done, failed);
        }
    }

    public static void clipOf(Playing pl, boolean small, Consumer<Clip> done, Consumer<String> failed) {
        List<int[]> f = pl.frames;
        Sound snd = pl.sound;
        if (f != null) {
            Clip c = new Clip(f, pl.listW, pl.listH, pl.listFps);
            c.sound = snd;
            done.accept(c);
        } else {
            byte[] mp4 = pl.mp4();
            if (mp4 == null) {
                failed.accept("Still loading...");
            } else {
                int w = pl.videoWidth();
                int h = pl.videoHeight();
                int fps = pl.fps();
                exports.execute(
                    () -> {
                        try {
                            String bad = Mp4Check.problem(mp4, 720, 1280);
                            if (bad != null) {
                                throw new IOException(bad);
                            }

                            Clip.Spec spec = small || w <= 144 && fps <= 12
                                ? Clip.SMALL
                                : new Clip.Spec(Math.min(w, 288), Math.min(h, 512), Math.min(fps, 30), 61, 6000000);
                            Clip c = Clip.fromBytes(mp4, spec);
                            c.sound = snd;
                            Minecraft.getInstance().execute(() -> done.accept(c));
                        } catch (Exception e) {
                            Minecraft.getInstance().execute(() -> failed.accept("Couldn't read that video"));
                        }
                    }
                );
            }
        }
    }

    public static boolean canCancel() {
        Upload u = upload;
        return encoding || u != null && u.sending;
    }

    public static void cancelPost() {
        Upload u = upload;
        if (encoding) {
            cancelEncode = true;
        }

        if (u != null && u.sending) {
            u.cancel();
            ThePhoneMod.relay.send((byte)-19, Proto.w().l(u.id).done());
        }

        posting = "";
        postError = "";
        encodePercent = -1;
        uploadPercent = -1;
    }

    public static void onUploadAck(long id, int received) {
        Upload u = upload;
        if (u != null && u.id == id) {
            u.ack(received);
        }
    }

    public static void post(Clip clip, Clip.Edit edit, String caption) {
        post(clip, edit, caption, true);
    }

    public static void post(Clip clip, Clip.Edit edit, String caption, boolean withSound) {
        if (!ThePhoneMod.relay.online()) {
            postError = ThePhoneMod.noService();
        } else {
            posting = "Making your video...";
            postError = "";
            encodePercent = -1;
            uploadPercent = -1;
            cancelEncode = false;
            encoding = true;
            boolean soundOk = withSound && clip.sound != null && Google.soundsOffered;
            posts.execute(() -> {
                try {
                    Clip rendered = clip.rendered(edit);
                    Sound edited = soundOk ? clip.soundFor(edit) : null;
                    if (bigOffered()) {
                        postBig(rendered, edited, caption);
                    } else {
                        postSmall(rendered, edited, caption);
                    }
                } catch (Mp4.Cancelled c) {
                    encoding = false;
                } catch (Exception e) {
                    encoding = false;
                    ThePhoneMod.LOG.warn("The Phone Mod: couldn't make a Mine video", e);
                    finishPosting("Couldn't make the video");
                }
            });
        }
    }

    private static void postSmall(Clip rendered, Sound edited, String caption) throws Exception {
        Clip small = rendered.withSound(edited).toSpec(Clip.SMALL);
        long t0 = System.currentTimeMillis();
        byte[] mp4 = Mp4.encode(small, 0, 1, null, (d, t) -> !cancelEncode);
        lastEncodeMs = System.currentTimeMillis() - t0;
        lastEncodeBytes = mp4.length;
        encoding = false;
        if (!cancelEncode) {
            byte[] sound = new byte[0];
            if (small.sound != null && !small.sound.empty()) {
                sound = small.sound.encodeFitting(250000);
            }

            if (sound.length > 250000) {
                sound = new byte[0];
            }

            lastSoundBytes = sound.length;
            lastPostKind = "small " + small.w + "x" + small.h + " " + small.frames.size() + " frames";
            byte[] snd = sound;
            if (mp4.length > 900000) {
                finishPosting("That video is too detailed to post. Try trimming it shorter.");
            } else {
                Minecraft.getInstance().execute(() -> {
                    posting = "Checking and posting...";
                    ThePhoneMod.relay.send((byte)58, snd.length > 0 ? Proto.w().s(caption).b(mp4).b(snd).done() : Proto.w().s(caption).b(mp4).done());
                });
            }
        }
    }

    private static void postBig(Clip rendered, Sound edited, String caption) throws Exception {
        byte[] sound = new byte[0];
        if (edited != null && !edited.empty()) {
            sound = edited.encodeFitting(600000);
        }

        if (sound.length > 600000) {
            sound = new byte[0];
        }

        lastSoundBytes = sound.length;
        Clip c = rendered.toSpec(
            Clip.BIG.w() >= rendered.w
                ? new Clip.Spec(rendered.w, rendered.h, Math.min(rendered.fps, Clip.BIG.fps()), Clip.BIG.maxSeconds(), Clip.BIG.maxBytes())
                : Clip.BIG
        );
        int max = c.big() ? Math.min(6000000, bigMaxBytes) - sound.length : 855000;
        lastPostKind = "big " + c.w + "x" + c.h + "@" + c.fps + " " + c.frames.size() + " frames";
        long t0 = System.currentTimeMillis();
        posting = "Preparing 0%";
        byte[] mp4 = Mp4.encodeTarget(c, max, (d, t) -> {
            int pcx = (int)(d * 100L / Math.max(1, t));
            encodePercent = pcx;
            if (!cancelEncode) {
                posting = "Preparing " + pcx + "%";
            }

            return !cancelEncode;
        });
        lastEncodeMs = System.currentTimeMillis() - t0;
        lastEncodeBytes = mp4.length;
        encodePercent = -1;
        encoding = false;
        if (!cancelEncode) {
            byte[] data = new byte[mp4.length + sound.length];
            System.arraycopy(mp4, 0, data, 0, mp4.length);
            System.arraycopy(sound, 0, data, mp4.length, sound.length);
            Upload u = new Upload(new Random().nextLong() & Long.MAX_VALUE, data);
            upload = u;
            u.sending = true;
            uploadChunks = 0;
            maxInFlight = 0;

            try {
                try {
                    long u0 = System.currentTimeMillis();
                    uploadPercent = 0;
                    posting = "Uploading 0%";
                    ThePhoneMod.relay
                        .send((byte)-16, Proto.w().l(u.id).s(caption).i(data.length).i(sound.length).i((int)Math.ceil(c.seconds())).i(c.w).i(c.h).done());
                    if (!u.await(() -> u.acked >= 0, 20000L)) {
                        uploadFailed(u, "The relay didn't take the video. Try again.");
                        return;
                    }

                    int sent = 0;

                    while (sent < data.length) {
                        int window = (ThePhoneMod.calls.state() != CallManager.State.NONE ? 1 : 4) * 65536;
                        int at = sent;
                        if (!u.await(() -> at - u.acked < window, 30000L)) {
                            uploadFailed(u, "The upload stalled. Try posting again.");
                            return;
                        }

                        int len = Math.min(65536, data.length - sent);
                        ThePhoneMod.relay.send((byte)-17, Proto.w().l(u.id).i(sent).b(Arrays.copyOfRange(data, sent, sent + len)).done());
                        sent += len;
                        uploadChunks++;
                        maxInFlight = Math.max(maxInFlight, sent - Math.max(0, u.acked));
                        int pc = (int)(Math.max(0, u.acked) * 100L / data.length);
                        uploadPercent = pc;
                        if (!u.cancelled) {
                            posting = "Uploading " + pc + "%";
                        }
                    }

                    if (!u.await(() -> u.acked >= data.length, 60000L)) {
                        uploadFailed(u, "The upload stalled. Try posting again.");
                        return;
                    }

                    uploadPercent = 100;
                    lastUploadMs = System.currentTimeMillis() - u0;
                    u.sending = false;
                    ThePhoneMod.relay.send((byte)-18, Proto.w().l(u.id).done());
                    posting = "Checking and posting...";
                } catch (InterruptedException e) {
                    uploadFailed(u, "The upload stopped.");
                }
            } finally {
                u.sending = false;
                if (upload == u) {
                    upload = null;
                }
            }
        }
    }

    private static void uploadFailed(Upload u, String why) {
        uploadPercent = -1;
        if (!u.cancelled) {
            String msg = u.failure != null
                ? u.failure
                : (!ThePhoneMod.relay.online() ? "Lost the connection to the relay while uploading. Try posting again." : why);
            if (u.failure == null && ThePhoneMod.relay.online()) {
                ThePhoneMod.relay.send((byte)-19, Proto.w().l(u.id).done());
            }

            finishPosting(msg);
        }
    }

    private static void finishPosting(String error) {
        Minecraft.getInstance().execute(() -> {
            posting = "";
            postError = error;
        });
    }

    public static void onPosted(long id) {
        posting = "";
        postError = "";
        uploadPercent = -1;
        lastPosted = id;
        dev.thephonemod.games.Rewards.count("mine_posts");
        feedAuthor = Proto.NO_ONE;
        refresh();
        ThePhoneMod.ui().onMinePosted(id);
    }

    public static boolean onError(String msg) {
        Upload u = upload;
        if (u != null) {
            u.fail(msg);
        }

        if (posting.isEmpty()) {
            return false;
        }

        posting = "";
        postError = msg;
        uploadPercent = -1;
        ThePhoneMod.ui().toast(msg);
        return true;
    }

    public static void debugPlay(long id, Clip c) {
        Playing p = new Playing(id);
        p.listW = c.w;
        p.listH = c.h;
        p.listFps = c.fps;
        p.frames = c.frames;
        p.sound = c.sound;
        synchronized (players) {
            players.put(id, p);
        }
    }

    public static String debugPlayer(long id) {
        Playing p = playing(id);
        return p == null
            ? "none"
            : (p.failed ? "failed " : "")
                + (p.ready() ? "ready " : "loading ")
                + p.videoWidth()
                + "x"
                + p.videoHeight()
                + " @"
                + p.fps()
                + " fps, "
                + p.count()
                + " frames ("
                + String.format(Locale.ROOT, "%.1f", (float)p.count() / Math.max(1, p.fps()))
                + " s), "
                + (p.parts ? "chunked " + p.received + "/" + p.total + " bytes" : "one frame")
                + ", sound "
                + (p.sound != null)
                + ", decoded "
                + (p.stream == null ? 0L : p.stream.decoded);
    }

    public static final class Playing {
        public final long id;
        public final Images.LiveTexture texture;
        volatile List<int[]> frames;
        volatile int listW = 144;
        volatile int listH = 256;
        volatile int listFps = 12;
        volatile VideoStream stream;
        public volatile Sound sound;
        public volatile boolean failed;
        volatile byte[] buf;
        volatile int total;
        volatile int soundBytes;
        volatile int received;
        volatile long lastPart;
        volatile long askedAt;
        volatile boolean parts;
        private long shown = -1L;
        private long startedAt;

        Playing(long id) {
            this.id = id;
            this.texture = new Images.LiveTexture("mine/v" + id, true);
        }

        void release() {
            VideoStream st = this.stream;
            if (st != null) {
                st.stop();
            }

            this.texture.clear();
        }

        public int fps() {
            VideoStream st = this.stream;
            return st != null ? st.fps : this.listFps;
        }

        public int count() {
            VideoStream st = this.stream;
            if (st != null) {
                return st.count;
            }

            List<int[]> f = this.frames;
            return f == null ? 0 : f.size();
        }

        public int videoWidth() {
            VideoStream st = this.stream;
            return st != null ? st.w : this.listW;
        }

        public int videoHeight() {
            VideoStream st = this.stream;
            return st != null ? st.h : this.listH;
        }

        public boolean prepare(boolean paused) {
            VideoStream st = this.stream;
            List<int[]> f = this.frames;
            if (st != null || f != null && !f.isEmpty()) {
                if (st != null && st.failed && this.shown < 0L) {
                    this.failed = true;
                    return false;
                }

                int fps = this.fps();
                long now = System.currentTimeMillis();
                if (this.startedAt == 0L) {
                    this.startedAt = now;
                }

                if (paused) {
                    this.startedAt = now - Math.max(0L, this.shown) * 1000L / fps;
                }

                long want = (now - this.startedAt) * fps / 1000L;
                if (st != null) {
                    VideoStream.Frame fr = st.take(want);
                    if (fr != null) {
                        this.shown = fr.seq();
                        this.texture.setArgb(fr.px(), st.w, st.h);
                    } else if (!paused && want > this.shown + 1L) {
                        this.startedAt = now - (this.shown + 1L) * 1000L / fps;
                    }
                } else {
                    long i = want % f.size();
                    if (i != this.shown) {
                        this.shown = i;
                        this.texture.setArgb(f.get((int)i), this.listW, this.listH);
                    }
                }

                int count = this.count();
                Sound snd = this.sound;
                if (snd != null && !Config.mineMuted && count > 0 && this.shown >= 0L) {
                    long len = count * 1000L / fps;
                    SoundPlayer.drive(
                        this,
                        snd,
                        paused ? Math.max(0L, this.shown) % count * 1000L / fps : (now - this.startedAt) % len,
                        len,
                        !paused,
                        SoundPlayer.masterVolume()
                    );
                }

                return this.shown >= 0L && this.texture.prepare();
            } else {
                return false;
            }
        }

        public boolean ready() {
            return this.frames != null || this.stream != null;
        }

        public List<int[]> frames() {
            return this.frames;
        }

        public byte[] mp4() {
            VideoStream st = this.stream;
            return st == null ? null : st.mp4;
        }

        public float progress() {
            int count = this.count();
            return count <= 0 ? 0.0F : (float)(Math.max(0L, this.shown) % count) / count;
        }

        public float download() {
            int t = this.total;
            return t <= 0 ? -1.0F : (float)this.received / t;
        }

        public boolean big() {
            return this.parts;
        }
    }

    public static final class Post {
        public final long id;
        public final UUID author;
        public final String name;
        public final String caption;
        public final long time;
        public int likes;
        public int views;
        public boolean liked;
        final byte[] thumbJpeg;
        Images.LiveTexture thumb;

        Post(long id, UUID author, String name, String caption, long time, int likes, boolean liked, int views, byte[] thumb) {
            this.id = id;
            this.author = author;
            this.name = name;
            this.caption = caption;
            this.time = time;
            this.likes = likes;
            this.liked = liked;
            this.views = views;
            this.thumbJpeg = thumb;
        }
    }

    static final class Upload {
        final long id;
        final byte[] data;
        volatile int acked = -1;
        volatile String failure;
        volatile boolean cancelled;
        volatile boolean sending;

        Upload(long id, byte[] data) {
            this.id = id;
            this.data = data;
        }

        synchronized void ack(int n) {
            this.acked = Math.max(this.acked, n);
            this.notifyAll();
        }

        synchronized void fail(String why) {
            if (this.failure == null) {
                this.failure = why;
            }

            this.notifyAll();
        }

        synchronized void cancel() {
            this.cancelled = true;
            this.notifyAll();
        }

        boolean stopped() {
            return this.cancelled || this.failure != null || !ThePhoneMod.relay.online();
        }

        synchronized boolean await(BooleanSupplier until, long ms) throws InterruptedException {
            long end = System.currentTimeMillis() + ms;

            while (!until.getAsBoolean() && !this.stopped()) {
                long left = end - System.currentTimeMillis();
                if (left <= 0L) {
                    return false;
                }

                this.wait(Math.min(left, 250L));
            }

            return until.getAsBoolean() && !this.stopped();
        }
    }
}
