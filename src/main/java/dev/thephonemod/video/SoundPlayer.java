package dev.thephonemod.video;

import dev.thephonemod.ThePhoneMod;
import java.util.Arrays;
import java.util.List;
import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.SourceDataLine;
import net.minecraft.client.Minecraft;
import net.minecraft.sounds.SoundSource;

public final class SoundPlayer {
    private static final AudioFormat FORMAT = new AudioFormat(48000.0F, 16, 1, true, false);
    private static volatile Object owner;
    private static volatile Sound sound;
    private static volatile long posMs;
    private static volatile long posAt;
    private static volatile long lengthMs;
    private static volatile long lastDrive;
    private static volatile boolean playing;
    private static volatile float gain = 1.0F;
    private static volatile Thread thread;
    private static int lastEventMs = -1;
    private static Object eventOwner;
    public static volatile long debugChunks;
    public static volatile long debugJumps;
    public static volatile long debugLeadSum;
    public static volatile long debugMaxLead;

    private SoundPlayer() {
    }

    public static void drive(Object who, Sound s, long position, long length, boolean play, float volume) {
        long now = System.currentTimeMillis();
        if (who != owner || s != sound) {
            owner = who;
            sound = s;
            lastEventMs = -1;
        }

        posMs = position;
        posAt = now;
        lengthMs = Math.max(1L, length);
        playing = play;
        gain = volume;
        lastDrive = now;
        if (s != null) {
            if (play && !s.events.isEmpty()) {
                int pos = (int)position;
                if (eventOwner != who) {
                    eventOwner = who;
                    lastEventMs = pos - 1;
                }

                if (pos < lastEventMs) {
                    fire(s.events, lastEventMs, (int)length, volume);
                    lastEventMs = -1;
                }

                if (pos - lastEventMs < 600) {
                    fire(s.events, lastEventMs, pos, volume);
                }

                lastEventMs = pos;
            } else {
                lastEventMs = (int)position;
            }

            if (s.hasTrack() && play && thread == null) {
                Thread t = new Thread(SoundPlayer::loop, "The Phone Mod video sound");
                t.setDaemon(true);
                thread = t;
                t.start();
            }
        }
    }

    private static void fire(List<Sound.Event> events, int after, int upTo, float volume) {
        for (Sound.Event e : events) {
            if (e.ms() > after && e.ms() <= upTo) {
                GameSounds.play(e, volume);
            }
        }
    }

    public static void stop() {
        lastDrive = 0L;
        owner = null;
    }

    private static void loop() {
        SourceDataLine line = null;

        try {
            line = AudioSystem.getSourceDataLine(FORMAT);
            line.open(FORMAT, 15360);
            line.start();
            byte[] out = new byte[1920];
            double cursor = -1.0;
            Object playingFor = null;
            float smooth = -1.0F;

            while (System.currentTimeMillis() - lastDrive < 400L) {
                Sound s = sound;
                if (s != null && s.hasTrack() && playing) {
                    short[] pcm = s.pcm;
                    long len = Math.max(1L, lengthMs * 48000L / 1000L);
                    long want = (posMs + System.currentTimeMillis() - posAt) * 48000L / 1000L % len;
                    int buffered = Math.max(0, (line.getBufferSize() - line.available()) / 2);
                    double step = 1.0;
                    if (cursor >= 0.0 && playingFor == owner) {
                        double lead = cursor - buffered - want;
                        lead -= Math.floor((lead + len / 2.0) / len) * len;
                        debugChunks++;
                        debugLeadSum += (long)lead;
                        debugMaxLead = Math.max(debugMaxLead, (long)Math.abs(lead));
                        if (Math.abs(lead) > 12000.0) {
                            debugJumps++;
                            cursor = (want + buffered) % len;
                        } else if (Math.abs(lead) > 960.0) {
                            step = lead > 0.0 ? 0.99 : 1.01;
                        }
                    } else {
                        cursor = (want + buffered) % len;
                    }

                    playingFor = owner;
                    float g = Math.max(0.0F, Math.min(1.5F, gain));
                    if (smooth < 0.0F) {
                        smooth = g;
                    }

                    for (int i = 0; i < 960; i++) {
                        smooth += (g - smooth) * 0.002F;
                        long at = (long)cursor;
                        double f = cursor - at;
                        int s0 = at < pcm.length ? pcm[(int)at] : 0;
                        long nx = (at + 1L) % len;
                        int s1 = nx < pcm.length ? pcm[(int)nx] : 0;
                        int v = (int)Math.round((s0 + (s1 - s0) * f) * smooth);
                        v = Math.max(0xFFFF8000, Math.min(32767, v));
                        out[2 * i] = (byte)v;
                        out[2 * i + 1] = (byte)(v >> 8);
                        cursor += step;
                        if (cursor >= len) {
                            cursor -= len;
                        }
                    }

                    line.write(out, 0, out.length);
                } else {
                    Arrays.fill(out, (byte)0);
                    line.write(out, 0, out.length);
                    cursor = -1.0;
                }
            }
        } catch (Exception e) {
            ThePhoneMod.LOG.info("The Phone Mod: couldn't play a video's sound: {}", e.toString());
        } finally {
            if (line != null) {
                line.stop();
                line.close();
            }

            thread = null;
        }
    }

    public static float masterVolume() {
        try {
            return (float)Minecraft.getInstance().options.getSoundSourceVolume(SoundSource.MASTER);
        } catch (RuntimeException e) {
            return 1.0F;
        }
    }
}
