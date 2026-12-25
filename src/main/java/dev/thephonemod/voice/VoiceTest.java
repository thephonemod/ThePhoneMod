package dev.thephonemod.voice;

import de.maxhenkel.voicechat.api.VoicechatServerApi;
import de.maxhenkel.voicechat.api.audiochannel.AudioChannel;
import de.maxhenkel.voicechat.api.opus.OpusEncoder;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import net.minecraft.client.Minecraft;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;

public final class VoiceTest {
    public static final AtomicInteger entityEvents = new AtomicInteger();
    public static final AtomicInteger locationalEvents = new AtomicInteger();
    public static final AtomicInteger staticEvents = new AtomicInteger();
    static volatile VoicechatServerApi server;

    private VoiceTest() {
    }

    public static boolean serverReady() {
        return server != null;
    }

    public static String setClientEnabled(boolean on) {
        try {
            Class<?> cm = Class.forName("de.maxhenkel.voicechat.voice.client.ClientManager");
            Object psm = cm.getMethod("getPlayerStateManager").invoke(null);
            psm.getClass().getMethod("setDisabled", boolean.class).invoke(psm, !on);
            return "ok";
        } catch (ReflectiveOperationException | RuntimeException e) {
            return "failed: " + e;
        }
    }

    public static boolean clientEnabled() {
        try {
            Class<?> cm = Class.forName("de.maxhenkel.voicechat.voice.client.ClientManager");
            Object psm = cm.getMethod("getPlayerStateManager").invoke(null);
            return !(Boolean)psm.getClass().getMethod("isDisabled").invoke(psm);
        } catch (ReflectiveOperationException | RuntimeException e) {
            return false;
        }
    }

    public static boolean clientConnected() {
        try {
            Class<?> cm = Class.forName("de.maxhenkel.voicechat.voice.client.ClientManager");
            Object client = cm.getMethod("getClient").invoke(null);
            if (client == null) {
                return false;
            }

            Object conn = client.getClass().getMethod("getConnection").invoke(client);
            return conn != null && (Boolean)conn.getClass().getMethod("isInitialized").invoke(conn);
        } catch (ReflectiveOperationException | RuntimeException e) {
            return false;
        }
    }

    public static String playTone(int seconds) {
        VoicechatServerApi api = server;
        IntegratedServer srv = Minecraft.getInstance().getSingleplayerServer();
        if (api != null && srv != null) {
            List<AudioChannel> channels = new ArrayList<>();
            StringBuilder what = new StringBuilder();
            srv.executeBlocking(
                () -> {
                    ServerPlayer p = srv.getPlayerList().getPlayers().get(0);
                    Entity near = null;

                    for (Entity e : p.level().getEntities(p, p.getBoundingBox().inflate(8.0))) {
                        if (!(e instanceof ServerPlayer)) {
                            near = e;
                            break;
                        }
                    }

                    if (near != null) {
                        channels.add(api.createEntityAudioChannel(UUID.randomUUID(), api.fromEntity(near)));
                        what.append("entity ").append(near.getType()).append(' ');
                    }

                    channels.add(
                        api.createLocationalAudioChannel(
                            UUID.randomUUID(), api.fromServerLevel(p.level()), api.createPosition(p.getX() + 3.0, p.getY() + 1.0, p.getZ())
                        )
                    );
                    what.append("+ a spot 3 blocks away");
                }
            );
            Thread t = new Thread(() -> {
                OpusEncoder enc = api.createEncoder();

                try {
                    long start = System.currentTimeMillis();
                    int frame = 0;

                    while (System.currentTimeMillis() - start < seconds * 1000L) {
                        short[] pcm = new short[960];
                        boolean on = frame / 10 % 3 != 2;

                        for (int i = 0; i < pcm.length; i++) {
                            pcm[i] = (short)(on ? Math.sin((frame * 960 + i) * 2 * Math.PI * 300.0 / 48000.0) * 12000.0 : 0.0);
                        }

                        byte[] opus = enc.encode(pcm);

                        for (AudioChannel c : channels) {
                            c.send(opus);
                        }

                        long due = start + ++frame * 20L;
                        long wait = due - System.currentTimeMillis();
                        if (wait > 0L) {
                            Thread.sleep(wait);
                        }
                    }

                    for (AudioChannel c : channels) {
                        c.flush();
                    }
                } catch (InterruptedException ignored) {
                } finally {
                    enc.close();
                }
            }, "The Phone Mod voice test tone");
            t.setDaemon(true);
            t.start();
            return what.toString();
        } else {
            return "no voice server";
        }
    }
}
