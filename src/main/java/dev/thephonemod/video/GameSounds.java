package dev.thephonemod.video;

import dev.thephonemod.Config;
import dev.thephonemod.ThePhoneMod;
import dev.thephonemod.call.AudioIO;
import dev.thephonemod.call.CallManager;
import dev.thephonemod.compat.Compat;
import dev.thephonemod.live.LiveAudio;
import dev.thephonemod.live.Mitch;
import dev.thephonemod.net.Google;
import dev.thephonemod.proto.Proto;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

public final class GameSounds {
    private static final Set<Object> ours = Collections.newSetFromMap(new WeakHashMap<>());
    private static boolean installed;
    private static final List<Sound.Event> pendingShare = new ArrayList<>();
    private static long lastShareSent;
    public static volatile int debugReceived;
    public static volatile int debugSent;
    public static final Map<String, Integer> debugPlayed = new ConcurrentHashMap<>();

    private GameSounds() {
    }

    public static void install() {
        if (!installed && Minecraft.getInstance().getSoundManager() != null) {
            installed = true;
            Compat.listenToSounds(GameSounds::onSound);
        }
    }

    private static void onSound(
        Object inst, String id, String source, float volume, float pitch, double x, double y, double z, boolean relative, boolean attenuated, boolean looping
    ) {
        if (!ours.remove(inst)) {
            if (!looping && !relative && !"music".equals(source) && !"master".equals(source) && !"ui".equals(source) && !"voice".equals(source)) {
                Player p = Minecraft.getInstance().player;
                if (p != null) {
                    Vec3 eye = p.getEyePosition();
                    double dx = x - eye.x;
                    double dy = y - eye.y;
                    double dz = z - eye.z;
                    if (!(dx * dx + dy * dy + dz * dz > 2304.0)) {
                        double yaw = Math.toRadians(p.getYRot());
                        double fx = -Math.sin(yaw);
                        double fz = Math.cos(yaw);
                        double rx = -Math.cos(yaw);
                        double rz = -Math.sin(yaw);
                        float right = (float)(dx * rx + dz * rz);
                        float forward = (float)(dx * fx + dz * fz);
                        float up = (float)dy;
                        if (Recorder.wantsGameSound()) {
                            Recorder.addEvent(id, source, volume, pitch, right, up, forward, false);
                        }

                        if ((sharing() || liveSharing()) && pendingShare.size() < 64) {
                            pendingShare.add(new Sound.Event(0, id, source, volume, pitch, right, up, forward, false));
                        }
                    }
                }
            }
        }
    }

    public static void play(Sound.Event e, float gain) {
        Player p = Minecraft.getInstance().player;
        if (p != null && !(gain <= 0.0F)) {
            debugPlayed.merge(e.id(), 1, Integer::sum);
            Vec3 eye = p.getEyePosition();
            double yaw = Math.toRadians(p.getYRot());
            double fx = -Math.sin(yaw);
            double fz = Math.cos(yaw);
            double rx = -Math.cos(yaw);
            double rz = -Math.sin(yaw);
            double x = eye.x + rx * e.right() + fx * e.forward();
            double z = eye.z + rz * e.right() + fz * e.forward();
            double y = eye.y + e.up();
            Compat.playSound(e.id(), e.source(), Math.min(4.0F, e.volume() * gain), e.pitch(), x, y, z, e.relative(), ours::add);
        }
    }

    public static boolean sharing() {
        return Config.shareGameSound && ThePhoneMod.calls.callId() != 0L && ThePhoneMod.calls.state() == CallManager.State.ACTIVE && Google.soundsOffered;
    }

    public static void tick() {
        install();
        if (!pendingShare.isEmpty()) {
            if (!sharing() && !liveSharing()) {
                pendingShare.clear();
            } else {
                long now = System.currentTimeMillis();
                if (now - lastShareSent >= 100L) {
                    lastShareSent = now;

                    try {
                        ByteArrayOutputStream b = new ByteArrayOutputStream();
                        DataOutputStream o = new DataOutputStream(b);
                        o.writeByte(pendingShare.size());

                        for (Sound.Event e : pendingShare) {
                            Sound.writeEvent(o, e);
                        }

                        o.flush();
                        if (sharing()) {
                            ThePhoneMod.relay.send((byte)63, Proto.w().l(ThePhoneMod.calls.callId()).b(b.toByteArray()).done());
                        }

                        if (liveSharing()) {
                            LiveAudio.sendSounds(b.toByteArray());
                        }

                        debugSent = debugSent + pendingShare.size();
                    } catch (IOException ignored) {
                    }

                    pendingShare.clear();
                }
            }
        }
    }

    public static boolean liveSharing() {
        return Config.mitchGameSound && Mitch.streaming() && Google.socialOffered;
    }

    public static void onLiveSounds(UUID streamer, byte[] data) {
        if (streamer.equals(Mitch.channel) && !Mitch.live) {
            float gain = Config.mediaVolume;

            try {
                DataInputStream in = new DataInputStream(new ByteArrayInputStream(data));
                int n = Math.min(64, in.readUnsignedByte());

                for (int i = 0; i < n; i++) {
                    play(Sound.readEvent(in), gain);
                    debugReceived++;
                }
            } catch (IOException ignored) {
            }
        }
    }

    public static void onCallSounds(long callId, UUID from, byte[] data) {
        if (callId == ThePhoneMod.calls.callId() && !AudioIO.deafened && !ThePhoneMod.data.blocked.containsKey(from)) {
            float gain = Config.playerVolume(from) * Config.callVolume;

            try {
                DataInputStream in = new DataInputStream(new ByteArrayInputStream(data));
                int n = Math.min(64, in.readUnsignedByte());

                for (int i = 0; i < n; i++) {
                    play(Sound.readEvent(in), gain);
                    debugReceived++;
                }
            } catch (IOException ignored) {
            }
        }
    }

    public interface Sink {
        void onSound(
            Object sound, String id, String source, float volume, float pitch, double x, double y, double z, boolean relative, boolean fades, boolean loops
        );
    }
}
