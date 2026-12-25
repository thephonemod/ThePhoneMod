package dev.thephonemod.call;

import dev.thephonemod.Config;
import dev.thephonemod.ThePhoneMod;
import dev.thephonemod.net.Presence;
import dev.thephonemod.tools.Alarms;
import java.io.BufferedInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.IntBuffer;
import java.nio.ShortBuffer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Stream;
import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioInputStream;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.Clip;
import javax.sound.sampled.FloatControl;
import javax.sound.sampled.FloatControl.Type;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import org.lwjgl.BufferUtils;
import org.lwjgl.stb.STBVorbis;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.system.libc.LibCStdlib;

public final class Ringtones {
    private static List<Tune> tunes;
    private static String playing;
    private static boolean looping;
    private static int ticks;
    private static Clip clip;
    private static long previewUntil;
    private static final int MAX_SECONDS = 600;
    private static final long MAX_PCM_BYTES = 125829120L;
    private static final Map<String, byte[]> PCM = new ConcurrentHashMap<>();
    private static final Map<String, AudioFormat> FORMATS = new ConcurrentHashMap<>();

    private Ringtones() {
    }

    private static List<Tune> tunes() {
        if (tunes == null) {
            SoundEvent bell = SoundEvents.NOTE_BLOCK_BELL.value();
            SoundEvent chime = SoundEvents.NOTE_BLOCK_CHIME.value();
            SoundEvent xylo = SoundEvents.NOTE_BLOCK_XYLOPHONE.value();
            SoundEvent bit = SoundEvents.NOTE_BLOCK_BIT.value();
            SoundEvent harp = SoundEvents.NOTE_BLOCK_HARP.value();
            SoundEvent pling = SoundEvents.NOTE_BLOCK_PLING.value();
            SoundEvent flute = SoundEvents.NOTE_BLOCK_FLUTE.value();
            tunes = List.of(
                new Tune("classic", "Classic", 30, List.of(new Note(bell, 15, 0), new Note(chime, 19, 0))),
                new Tune(
                    "chimes",
                    "Chimes",
                    40,
                    List.of(
                        new Note(chime, 12, 0), new Note(chime, 16, 3), new Note(chime, 19, 6), new Note(chime, 24, 9)
                    )
                ),
                new Tune(
                    "marimba",
                    "Marimba",
                    40,
                    List.of(
                        new Note(xylo, 19, 0),
                        new Note(xylo, 16, 3),
                        new Note(xylo, 12, 6),
                        new Note(xylo, 16, 9),
                        new Note(xylo, 19, 12),
                        new Note(xylo, 24, 15)
                    )
                ),
                new Tune(
                    "retro",
                    "Retro",
                    36,
                    List.of(
                        new Note(bit, 12, 0),
                        new Note(bit, 12, 3),
                        new Note(bit, 19, 6),
                        new Note(bit, 24, 9),
                        new Note(bit, 19, 15)
                    )
                ),
                new Tune(
                    "harp",
                    "Harp",
                    44,
                    List.of(
                        new Note(harp, 7, 0),
                        new Note(harp, 11, 2),
                        new Note(harp, 14, 4),
                        new Note(harp, 19, 6),
                        new Note(harp, 23, 8),
                        new Note(harp, 19, 12),
                        new Note(harp, 14, 14)
                    )
                ),
                new Tune("beeps", "Beeps", 30, List.of(new Note(pling, 18, 0), new Note(pling, 18, 4))),
                new Tune(
                    "breeze",
                    "Breeze",
                    50,
                    List.of(
                        new Note(flute, 12, 0), new Note(flute, 14, 6), new Note(flute, 16, 12), new Note(flute, 9, 20)
                    )
                )
            );
        }

        return tunes;
    }

    public static Path folder() {
        return Config.dataDir().resolve("ringtones");
    }

    public static List<Choice> choices() {
        List<Choice> out = new ArrayList<>();

        for (Tune t : tunes()) {
            out.add(new Choice("builtin:" + t.id(), t.name()));
        }

        try {
            Files.createDirectories(folder());

            try (Stream<Path> s = Files.list(folder())) {
                s.<String>map(p -> p.getFileName().toString())
                    .filter(Ringtones::supported)
                    .sorted(String.CASE_INSENSITIVE_ORDER)
                    .forEach(n -> out.add(new Choice("file:" + n, n.substring(0, n.lastIndexOf('.')))));
            }
        } catch (IOException e) {
            ThePhoneMod.LOG.warn("The Phone Mod: couldn't read the ringtones folder", e);
        }

        return out;
    }

    private static boolean supported(String name) {
        String n = name.toLowerCase(Locale.ROOT);
        return n.endsWith(".ogg") || n.endsWith(".wav");
    }

    public static String nameOf(String id) {
        if (id == null) {
            return "Default";
        }

        if (id.startsWith("builtin:")) {
            for (Tune t : tunes()) {
                if (id.equals("builtin:" + t.id())) {
                    return t.name();
                }
            }

            return "Classic";
        } else {
            String n = id.substring(id.indexOf(':') + 1);
            return n.contains(".") ? n.substring(0, n.lastIndexOf('.')) : n;
        }
    }

    public static String forCaller(UUID from) {
        String own = from == null ? null : Config.ringtoneFor.get(from);
        return own != null ? own : Config.ringtoneSound;
    }

    public static void tick(boolean ringing, UUID ringFrom) {
        Alarms.Alarm alarm = Alarms.ringing();
        if (alarm != null || ringing && Config.ringtone && !Presence.dnd()) {
            String want = alarm != null ? alarm.sound : forCaller(ringFrom);
            if (!looping || !want.equals(playing)) {
                start(want, true);
            }
        } else if (looping) {
            stop();
        }

        if (!looping && playing != null && System.currentTimeMillis() > previewUntil) {
            stop();
        }

        if (playing != null && playing.startsWith("builtin:")) {
            Tune tune = tune(playing);
            int at = looping ? ticks % tune.period() : ticks;

            for (Note n : tune.notes()) {
                if (n.tick() == at) {
                    Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(n.sound(), pitch(n.semitone()), 0.8F));
                }
            }

            ticks++;
        }
    }

    public static void preview(String id) {
        start(id, false);
        long ms = clip != null ? clip.getMicrosecondLength() / 1000L + 250L : 4000L;
        previewUntil = System.currentTimeMillis() + ms;
    }

    public static void stop() {
        playing = null;
        looping = false;
        ticks = 0;
        if (clip != null) {
            clip.stop();
            clip.close();
            clip = null;
        }
    }

    private static void start(String id, boolean loop) {
        stop();
        playing = id;
        looping = loop;
        if (id.startsWith("file:")) {
            try {
                clip = clipFor(id.substring(5));
                if (loop) {
                    clip.loop(-1);
                } else {
                    clip.start();
                }
            } catch (Exception e) {
                ThePhoneMod.LOG.warn("The Phone Mod: couldn't play ringtone {}; using Classic", id, e);
                playing = "builtin:classic";
            }
        }
    }

    private static Tune tune(String id) {
        for (Tune t : tunes()) {
            if (id.equals("builtin:" + t.id())) {
                return t;
            }
        }

        return tunes().get(0);
    }

    private static float pitch(int semitone) {
        return (float)Math.pow(2.0, (semitone - 12) / 12.0);
    }

    private static Clip clipFor(String file) throws Exception {
        Path p = folder().resolve(file).normalize();
        if (p.startsWith(folder()) && supported(file)) {
            String key = file + "@" + Files.getLastModifiedTime(p).toMillis();
            if (!PCM.containsKey(key)) {
                PCM.clear();
                FORMATS.clear();
                decode(p, key);
            }

            AudioFormat fmt = FORMATS.get(key);
            byte[] data = PCM.get(key);
            Clip c = AudioSystem.getClip();
            c.open(fmt, data, 0, data.length);
            if (c.isControlSupported(Type.MASTER_GAIN)) {
                float vol = Math.max(1.0E-4F, Minecraft.getInstance().options.getSoundSourceVolume(SoundSource.MASTER) * 0.8F);
                FloatControl gain = (FloatControl)c.getControl(Type.MASTER_GAIN);
                gain.setValue(Math.max(gain.getMinimum(), Math.min(gain.getMaximum(), (float)(20.0 * Math.log10(vol)))));
            }

            return c;
        } else {
            throw new IOException("not a ringtone file: " + file);
        }
    }

    private static void decode(Path p, String key) throws Exception {
        if (Files.size(p) > 20971520L) {
            throw new IOException("ringtone file is over 20 MB");
        }

        if (p.toString().toLowerCase(Locale.ROOT).endsWith(".wav")) {
            try (
                InputStream in = Files.newInputStream(p);
                AudioInputStream ais = AudioSystem.getAudioInputStream(new BufferedInputStream(in));
            ) {
                AudioFormat src = ais.getFormat();
                AudioFormat pcm = new AudioFormat(src.getSampleRate(), 16, src.getChannels(), true, false);

                try (AudioInputStream conv = AudioSystem.getAudioInputStream(pcm, ais)) {
                    int max = (int)Math.min(125829120L, (long)(pcm.getSampleRate() * pcm.getChannels() * 2.0F * 600.0F));
                    PCM.put(key, conv.readNBytes(max));
                    FORMATS.put(key, pcm);
                }
            }
        } else {
            byte[] bytes = Files.readAllBytes(p);
            ByteBuffer buf = BufferUtils.createByteBuffer(bytes.length).put(bytes);
            buf.flip();
            try (MemoryStack stack = MemoryStack.stackPush()) {
                IntBuffer channels = stack.mallocInt(1);
                IntBuffer rate = stack.mallocInt(1);
                ShortBuffer samples = STBVorbis.stb_vorbis_decode_memory(buf, channels, rate);
                if (samples == null) {
                    throw new IOException("not a valid OGG Vorbis file");
                }

                try {
                    int ch = channels.get(0);
                    int hz = rate.get(0);
                    int n = (int)Math.min(samples.remaining(), Math.min(62914560L, (long)hz * ch * 600L));
                    byte[] out = new byte[n * 2];

                    for (int i = 0; i < n; i++) {
                        short v = samples.get(i);
                        out[2 * i] = (byte)v;
                        out[2 * i + 1] = (byte)(v >> 8);
                    }

                    PCM.put(key, out);
                    FORMATS.put(key, new AudioFormat(hz, 16, ch, true, false));
                } finally {
                    LibCStdlib.free(samples);
                }
            }
        }
    }

    public static long debugLengthMs() {
        return clip == null ? -1L : clip.getMicrosecondLength() / 1000L;
    }

    public static long debugPreviewLeftMs() {
        return previewUntil - System.currentTimeMillis();
    }

    public static String debugPlaying() {
        return playing + (clip != null ? (clip.isRunning() ? " (file playing)" : " (file stopped)") : "");
    }

    public record Choice(String id, String name) {
    }

    private record Note(SoundEvent sound, int semitone, int tick) {
    }

    private record Tune(String id, String name, int period, List<Note> notes) {
    }
}
