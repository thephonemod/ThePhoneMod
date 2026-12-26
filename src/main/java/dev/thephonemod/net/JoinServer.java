package dev.thephonemod.net;

import dev.thephonemod.ThePhoneMod;
import dev.thephonemod.compat.Compat;
import dev.thephonemod.games.Rewards;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.ServerList;
import net.minecraft.client.multiplayer.resolver.ServerAddress;
import net.minecraft.network.chat.Component;

public final class JoinServer {
    public enum Can {
        YES,
        HERE,
        SINGLEPLAYER,
        NO_ADDRESS
    }

    private JoinServer() {
    }

    public static Can check(Share.Status s) {
        if (!s.active || s.server.isEmpty()) {
            return Can.NO_ADDRESS;
        } else if (s.server.startsWith(Share.SINGLEPLAYER)) {
            return Can.SINGLEPLAYER;
        } else if (s.server.equals(Share.currentServer())) {
            return Can.HERE;
        } else {
            return s.server.length() <= 255 && s.server.matches("[A-Za-z0-9._:\\[\\]-]+") && ServerAddress.isValidAddress(s.server) ? Can.YES : Can.NO_ADDRESS;
        }
    }

    public static boolean home(String server) {
        return server.matches("(localhost|127\\.|10\\.|192\\.168\\.|169\\.254\\.|172\\.(1[6-9]|2\\d|3[01])\\.).*");
    }

    public static void join(Share.Status s) {
        if (check(s) != Can.YES) {
            return;
        }

        String ip = s.server;
        Minecraft mc = Minecraft.getInstance();
        Rewards.count("joins");
        mc.execute(() -> {
            try {
                if (mc.level != null) {
                    Compat.leaveWorld(Component.literal("Joining " + ip));
                }

                ServerList all = new ServerList(mc);
                all.load();
                ServerData raw = all.get(ip);
                if (raw == null) {
                    raw = new ServerData(s.name.isEmpty() ? ip : s.name + "'s server", ip, ServerData.Type.OTHER);
                }

                ConnectScreen.startConnecting(new JoinMultiplayerScreen(new TitleScreen()), mc, ServerAddress.parseString(ip), raw, false, null);
            } catch (RuntimeException e) {
                ThePhoneMod.LOG.warn("Could not join a friend's server", e);
                ThePhoneMod.ui().toast("Couldn't join that server");
            }
        });
    }
}
