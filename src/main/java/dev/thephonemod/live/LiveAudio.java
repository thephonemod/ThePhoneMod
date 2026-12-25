package dev.thephonemod.live;

import dev.thephonemod.Config;
import dev.thephonemod.ThePhoneMod;
import dev.thephonemod.call.AudioIO;
import dev.thephonemod.call.CallManager;
import dev.thephonemod.call.JitterBuffer;
import dev.thephonemod.call.NoiseGate;
import dev.thephonemod.call.VoiceCodec;
import dev.thephonemod.net.Google;
import dev.thephonemod.proto.Proto;
import dev.thephonemod.video.GameSounds;
import java.util.Arrays;
import java.util.UUID;
import java.util.function.Supplier;
import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.SourceDataLine;
import javax.sound.sampled.TargetDataLine;
import net.minecraft.client.Minecraft;

public final class LiveAudio {
    private static final int FRAME = 960;
    private static final AudioFormat FORMAT = new AudioFormat(48000.0F, 16, 1, true, false);
    private static volatile Thread micThread;
    private static volatile Thread speakerThread;
    private static volatile UUID hearing;
    private static volatile JitterBuffer buffer;
    private static volatile long lastPacketAt;
    public static volatile float sendLevel;
    public static volatile float hearLevel;
    public static volatile int debugSent;
    public static volatile int debugHeard;
    public static volatile Supplier<short[]> debugMic;

    private LiveAudio() {
    }

    public static boolean offered() {
        return ThePhoneMod.relay.online() && Google.socialOffered;
    }

    public static void tick() {
        boolean want = Mitch.streaming() && Config.mitchMic && offered() && ThePhoneMod.calls.state() == CallManager.State.NONE;
        if (want && (micThread == null || !micThread.isAlive())) {
            Thread t = new Thread(LiveAudio::micLoop, "The Phone Mod stream mic");
            t.setDaemon(true);
            t.setPriority(10);
            micThread = t;
            t.start();
        }

        UUID h = hearing;
        if (h != null && (!h.equals(Mitch.channel) || Mitch.live || System.currentTimeMillis() - lastPacketAt > 10000L)) {
            hearing = null;
        }
    }

    private static boolean micWanted() {
        return Mitch.streaming() && Config.mitchMic && offered() && ThePhoneMod.calls.state() == CallManager.State.NONE;
    }

    private static void micLoop() {
        VoiceCodec.Encoder enc = new VoiceCodec.Encoder();
        NoiseGate gate = new NoiseGate(48000);
        TargetDataLine line = null;
        boolean wasSending = false;
        int failures = 0;

        try {
            while (micWanted()) {
                Supplier<short[]> fake = debugMic;
                short[] pcm;
                if (fake != null) {
                    pcm = fake.get();
                    sleep(20L);
                } else {
                    try {
                        if (line == null) {
                            line = AudioIO.openMic48();
                        }

                        byte[] buf = new byte[1920];
                        int read = 0;
                        long start = System.nanoTime();

                        while (read < buf.length && micWanted()) {
                            int n = line.read(buf, read, buf.length - read);
                            if (n <= 0 && System.nanoTime() - start > 2000000000L) {
                                throw new IllegalStateException("microphone stopped");
                            }

                            read += Math.max(0, n);
                        }

                        if (read < buf.length) {
                            break;
                        }

                        pcm = new short[960];

                        for (int i = 0; i < 960; i++) {
                            pcm[i] = (short)(buf[2 * i] & 0xFF | buf[2 * i + 1] << 8);
                        }

                        failures = 0;
                    } catch (Exception e) {
                        if (line != null) {
                            line.close();
                        }

                        line = null;
                        if (++failures == 1) {
                            ThePhoneMod.LOG.warn("The Phone Mod: the stream couldn't use the microphone, retrying", e);
                        }

                        sleep(Math.min(5000L, 500L * failures));
                        continue;
                    }
                }

                if (pcm != null && pcm.length == 960) {
                    boolean voice = gate.process(pcm, Config.noiseSuppression);
                    sendLevel = voice ? level(pcm) : 0.0F;
                    if (!voice) {
                        if (wasSending) {
                            send(enc.endMarker());
                        }

                        wasSending = false;
                    } else {
                        wasSending = true;
                        send(enc.encode(pcm));
                        debugSent++;
                    }
                }
            }

            if (wasSending) {
                send(enc.endMarker());
            }
        } finally {
            if (line != null) {
                line.close();
            }

            sendLevel = 0.0F;
        }
    }

    private static void send(byte[] packet) {
        if (Mitch.streaming()) {
            ThePhoneMod.relay.send((byte)-8, Proto.w().i(1).b(packet).done());
        }
    }

    public static void sendSounds(byte[] batch) {
        if (Mitch.streaming() && offered()) {
            ThePhoneMod.relay.send((byte)-8, Proto.w().i(2).b(batch).done());
        }
    }

    public static void onAudio(UUID streamer, int kind, byte[] data) {
        if (streamer.equals(Mitch.channel) && !Mitch.live) {
            if (kind == 2) {
                Minecraft.getInstance().execute(() -> GameSounds.onLiveSounds(streamer, data));
            } else if (kind == 1 && data.length >= 2 && data.length <= 1500) {
                lastPacketAt = System.currentTimeMillis();
                if (!streamer.equals(hearing) || buffer == null) {
                    buffer = new JitterBuffer();
                    hearing = streamer;
                }

                buffer.push(data);
                debugHeard++;
                if (speakerThread == null || !speakerThread.isAlive()) {
                    Thread t = new Thread(LiveAudio::speakerLoop, "The Phone Mod stream speaker");
                    t.setDaemon(true);
                    t.setPriority(10);
                    speakerThread = t;
                    t.start();
                }
            }
        }
    }

    private static void speakerLoop() {
        SourceDataLine line = null;
        byte[] out = new byte[1920];

        try {
            line = AudioSystem.getSourceDataLine(FORMAT);
            line.open(FORMAT, 7680);
            line.start();

            for (; hearing != null; line.write(out, 0, out.length)) {
                JitterBuffer jb = buffer;
                short[] pcm = jb == null ? null : jb.next();
                float vol = Config.mediaVolume;
                if (pcm == null) {
                    Arrays.fill(out, (byte)0);
                    hearLevel *= 0.8F;
                } else {
                    hearLevel = level(pcm);

                    for (int i = 0; i < 960; i++) {
                        int v = Math.max(0xFFFF8000, Math.min(32767, Math.round(pcm[i] * vol)));
                        out[2 * i] = (byte)v;
                        out[2 * i + 1] = (byte)(v >> 8);
                    }
                }
            }
        } catch (Exception e) {
            ThePhoneMod.LOG.warn("The Phone Mod: couldn't play a stream's sound", e);
        } finally {
            if (line != null) {
                line.stop();
                line.close();
            }

            hearLevel = 0.0F;
        }
    }

    private static float level(short[] pcm) {
        long sum = 0L;

        for (short s : pcm) {
            sum += (long)s * s;
        }

        return (float)Math.min(1.0, Math.sqrt((double)sum / pcm.length) / 32768.0 * 6.0);
    }

    private static void sleep(long ms) {
        try {
            Thread.sleep(ms);
        } catch (InterruptedException ignored) {
        }
    }
}
