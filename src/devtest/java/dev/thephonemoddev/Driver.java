package dev.thephonemoddev;

import dev.phonelink.HandPhone;
import dev.phonelink.PhoneLink;
import dev.phonelink.compat.Compat;
import dev.phonelink.ui.PhoneUi;
import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.UUID;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;

public final class Driver implements ClientModInitializer {
    private static long freeze;
    private final Path in = Path.of("cmd.txt"), out = Path.of("out.txt");
    private final ArrayDeque<String> queue = new ArrayDeque<>();
    private int wait;
    private float[] drag;
    private int dragAt, dragTicks;

    @Override
    public void onInitializeClient() {
        try { Files.deleteIfExists(in); Files.writeString(out, ""); } catch (IOException ignored) {}
        ClientTickEvents.START_CLIENT_TICK.register(mc -> { long f = freeze; freeze = 0; if (f > 0) try { Thread.sleep(f); } catch (InterruptedException ignored) {} });
        ClientTickEvents.END_CLIENT_TICK.register(mc -> tick());
    }

    private void say(String s) {
        try { Files.writeString(out, s + "\n", StandardOpenOption.CREATE, StandardOpenOption.APPEND); } catch (IOException ignored) {}
    }

    private void tick() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level != null && !Compat.phoneOpen()) mc.mouseHandler.releaseMouse();
        if (Files.exists(in)) {
            try { queue.addAll(Files.readAllLines(in)); Files.delete(in); } catch (IOException e) { return; }
        }
        if (drag != null) { stepDrag(); return; }
        if (wait > 0) { wait--; return; }
        while (!queue.isEmpty() && wait == 0 && drag == null) {
            String l = queue.poll().strip();
            if (l.isEmpty() || l.startsWith("#")) continue;
            try { String r = run(l); say("> " + l + (r == null ? "" : "\n" + r)); }
            catch (Throwable t) { say("> " + l + "\nERR " + t + " " + Arrays.toString(Arrays.copyOf(t.getStackTrace(), 5)) + (t.getCause() != null ? " cause " + t.getCause() + " " + Arrays.toString(Arrays.copyOf(t.getCause().getStackTrace(), 6)) : "")); }
        }
    }

    private float[] at(float x, float y) {
        int[] r = PhoneLink.ui().debugScreenRect();
        if (HandPhone.handMode()) {
            float[] p = HandPhone.toScreen(r[0] + x, r[1] + y);
            if (p != null) return p;
        }
        return new float[]{r[0] + x, r[1] + y};
    }

    private void mouse(float[] p) { PhoneUi.debugMouse = new int[]{Math.round(p[0]), Math.round(p[1])}; }

    private void stepDrag() {
        PhoneUi ui = PhoneLink.ui();
        dragAt++;
        float k = Math.min(1, dragAt / (float) dragTicks);
        float[] p = at(drag[0] + (drag[2] - drag[0]) * k, drag[1] + (drag[3] - drag[1]) * k);
        mouse(p);
        ui.mouseDragged(p[0], p[1], 0);
        if (dragAt > dragTicks + 1) {
            if (drag[4] == 0) ui.mouseReleased(p[0], p[1], 0);
            drag = null;
        }
    }

    private String run(String l) throws Exception {
        Minecraft mc = Minecraft.getInstance();
        PhoneUi ui = PhoneLink.ui();
        String[] a = l.split("\\s+");
        String rest = l.substring(a[0].length()).strip();
        switch (a[0]) {
            case "world" -> Compat.createTestWorld(rest, Compat.currentScreen());
            case "load" -> mc.createWorldOpenFlows().openWorld(rest, () -> {});
            case "wait" -> wait = Integer.parseInt(a[1]);
            case "open" -> Compat.openPhone();
            case "press" -> Compat.pressKey(Integer.parseInt(a[1]));
            case "key" -> ui.keyPressed(Integer.parseInt(a[1]), a.length > 2 ? Integer.parseInt(a[2]) : 0);
            case "text" -> ui.charTyped(rest);
            case "close" -> Compat.closeScreen();
            case "putout" -> ui.debugBackOut();
            case "show" -> ui.debugShow(a[1], a.length > 2 ? UUID.fromString(a[2]) : null);
            case "app" -> { return ui.debugApp() + " screen=" + Arrays.toString(ui.debugScreenRect()) + " toast=" + ui.lastToast; }
            case "tap" -> { float[] p = at(Float.parseFloat(a[1]), Float.parseFloat(a[2])); mouse(p); boolean r = ui.mouseClicked(p[0], p[1], 0); ui.mouseReleased(p[0], p[1], 0); return "" + r; }
            case "down" -> { float[] p = at(Float.parseFloat(a[1]), Float.parseFloat(a[2])); mouse(p); ui.mouseClicked(p[0], p[1], 0); }
            case "up" -> { float[] p = at(Float.parseFloat(a[1]), Float.parseFloat(a[2])); mouse(p); ui.mouseReleased(p[0], p[1], 0); }
            case "drag", "move" -> {
                drag = new float[]{Float.parseFloat(a[1]), Float.parseFloat(a[2]), Float.parseFloat(a[3]), Float.parseFloat(a[4]), a[0].equals("move") ? 1 : 0};
                dragTicks = a.length > 5 ? Integer.parseInt(a[5]) : 6;
                dragAt = 0;
                if (drag[4] == 0) { float[] p = at(drag[0], drag[1]); mouse(p); ui.mouseClicked(p[0], p[1], 0); }
            }
            case "hover" -> { if (a[1].equals("off")) PhoneUi.debugMouse = null; else mouse(at(Float.parseFloat(a[1]), Float.parseFloat(a[2]))); }
            case "wheel" -> ui.mouseScrolled(Double.parseDouble(a[1]));
            case "shot" -> { Compat.saveScreenshot(rest + ".png", () -> say("saved " + rest)); wait = 3; }
            case "mc" -> mc.player.connection.sendCommand(rest);
            case "look" -> { mc.player.setYRot(Float.parseFloat(a[1])); mc.player.setXRot(Float.parseFloat(a[2])); }
            case "view" -> mc.options.setCameraType(net.minecraft.client.CameraType.values()[Integer.parseInt(a[1])]);
            case "scale" -> { mc.options.guiScale().set(Integer.parseInt(a[1])); Vary.resize(mc); }
            case "case" -> dev.phonelink.games.Cases.wear(Integer.parseInt(a[1]) < 0 ? null : dev.phonelink.games.Cases.READY.get(Integer.parseInt(a[1])));
            case "walk" -> mc.options.keyUp.setDown(a[1].equals("1"));
            case "looks" -> {
                var mine = dev.phonelink.net.PhoneLooks.mine();
                byte[] b = dev.phonelink.net.PhoneLooks.encode(mine);
                var back = dev.phonelink.net.PhoneLooks.decode(net.minecraft.client.Minecraft.getInstance().player.getUUID(), b, new byte[0]);
                return b.length + " bytes, same: " + mine.equals(back) + (mine.equals(back) ? "" : "\n" + mine + "\n" + back);
            }
            case "ring" -> PhoneLink.calls.call(PhoneLink.data.person(UUID.fromString(a[1])), a[2].equals("video"));
            case "calls" -> {
                var c = PhoneLink.calls;
                StringBuilder b = new StringBuilder(c.state() + " video=" + c.video() + " group=" + c.isGroup() + " s=" + c.seconds() + " with=" + c.participants().values());
                for (UUID id : c.participants().keySet()) b.append(" ").append(c.nameOf(id)).append(" picture=").append(c.seen(id)).append(" level=").append(c.level(id));
                return b + " camera=" + dev.phonelink.media.CameraFeed.fps() + "/s";
            }
            case "sendpic" -> PhoneLink.sendText(UUID.fromString(a[1]), a[2], a[3]);
            case "leave" -> mc.disconnectFromWorld(net.minecraft.network.chat.Component.literal("bye"));
            case "group" -> {
                java.util.List<UUID> who = new java.util.ArrayList<>();
                for (int i = 2; i < a.length; i++) who.add(UUID.fromString(a[i]));
                PhoneLink.createGroup(a[1], who);
            }
            case "groups" -> {
                StringBuilder b = new StringBuilder();
                for (var g : PhoneLink.data.groups.values()) b.append(g.name).append(g.members.values()).append(" call=").append(g.activeCall != 0L).append("; ");
                return b.toString();
            }
            case "groupring" -> PhoneLink.calls.callGroup(PhoneLink.data.groups.values().stream().filter(g -> g.name.equals(a[1])).findFirst().orElseThrow(), a[2].equals("video"));
            case "ended" -> { return String.valueOf(PhoneLink.calls.ended()); }
            case "overlaps" -> {
                int[] r = ui.debugScreenRect();
                int bar = r[1] + r[3] - 9;
                StringBuilder b = new StringBuilder();
                for (Object h : (java.util.List<?>) field(ui, "hits").get(ui)) {
                    int x1 = ((Number) field(h, "x1").get(h)).intValue(), y1 = ((Number) field(h, "y1").get(h)).intValue();
                    int x2 = ((Number) field(h, "x2").get(h)).intValue(), y2 = ((Number) field(h, "y2").get(h)).intValue();
                    if (y1 < bar && y2 > bar && y2 - y1 < 40 && x2 - x1 < r[2] - 2) b.append(x1).append(',').append(y1).append('-').append(x2).append(',').append(y2).append(" over by ").append(y2 - bar).append(" of ").append(y2 - y1).append("; ");
                }
                return ui.debugApp() + ": " + b;
            }
            case "tone" -> {
                int secs = Integer.parseInt(a[1]);
                Thread t = new Thread(() -> {
                    UUID someone = new UUID(7, 7);
                    long next = System.nanoTime();
                    for (int f = 0; f < secs * 50; f++) {
                        short[] pcm = new short[960];
                        for (int i = 0; i < 960; i++) pcm[i] = (short)(9000 * Math.sin((f * 960L + i) * 2 * Math.PI * 440 / 48000));
                        dev.phonelink.call.AudioIO.onNearbyVoice(someone, pcm, 1.0F);
                        next += 20_000_000L;
                        try { Thread.sleep(Math.max(0, (next - System.nanoTime()) / 1_000_000L)); } catch (InterruptedException e) { return; }
                    }
                });
                t.setDaemon(true);
                t.start();
                return "tone " + secs + " s";
            }
            case "hud" -> { return String.valueOf(Class.forName("dev.thephonemoddev.HudCount").getMethod("take").invoke(null)); }
            case "fps" -> { return "" + mc.getFps(); }
            case "get" -> { return String.valueOf(value(a[1])); }
            case "set" -> set(a[1], rest.substring(a[1].length()).strip());
            case "call" -> { return call(a); }
            case "freeze" -> freeze = Long.parseLong(a[1]);
            case "quit" -> mc.stop();
            default -> { return "unknown"; }
        }
        return null;
    }

    private static Object start(String path, String[] leaf) throws Exception {
        String[] p = path.split("\\.");
        Object o;
        int i = 1;
        if (p[0].equals("ui")) o = PhoneLink.ui();
        else {
            StringBuilder n = new StringBuilder("dev.phonelink");
            i = 0;
            Class<?> c = null;
            while (c == null && i < p.length) {
                n.append('.').append(p[i++]);
                try { c = Class.forName(n.toString()); } catch (ClassNotFoundException e) { c = null; }
            }
            o = c;
        }
        for (; i < p.length - 1; i++) { Field f = field(o, p[i]); o = f.get(o instanceof Class ? null : o); }
        leaf[0] = p[p.length - 1];
        return o;
    }

    private static Field field(Object o, String n) throws Exception {
        for (Class<?> c = o instanceof Class<?> k ? k : o.getClass(); c != null; c = c.getSuperclass()) {
            try { Field f = c.getDeclaredField(n); f.setAccessible(true); return f; } catch (NoSuchFieldException ignored) {}
        }
        throw new NoSuchFieldException(n);
    }

    private static Object value(String path) throws Exception {
        String[] leaf = new String[1];
        Object o = start(path, leaf);
        Object v = field(o, leaf[0]).get(o instanceof Class ? null : o);
        return v instanceof int[] x ? Arrays.toString(x) : v instanceof float[] y ? Arrays.toString(y) : v;
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static Object parse(Class<?> t, String v) {
        if (t == int.class) return Integer.decode(v);
        if (t == long.class) return Long.parseLong(v);
        if (t == float.class) return Float.parseFloat(v);
        if (t == double.class) return Double.parseDouble(v);
        if (t == boolean.class) return Boolean.parseBoolean(v);
        if (t == UUID.class) return UUID.fromString(v);
        if (t == float[].class) { if (v.equals("null")) return null; String[] p = v.split(","); float[] r = new float[p.length]; for (int i = 0; i < r.length; i++) r[i] = Float.parseFloat(p[i]); return r; }
        if (t.isEnum()) return Enum.valueOf((Class) t, v);
        return v.equals("null") ? null : v.replace('_', ' ');
    }

    private static void set(String path, String v) throws Exception {
        String[] leaf = new String[1];
        Object o = start(path, leaf);
        Field f = field(o, leaf[0]);
        f.set(o instanceof Class ? null : o, parse(f.getType(), v));
    }

    private static String call(String[] a) throws Exception {
        String[] leaf = new String[1];
        Object o = start(a[1], leaf);
        for (Class<?> c = o instanceof Class<?> k ? k : o.getClass(); c != null; c = c.getSuperclass())
            for (Method m : c.getDeclaredMethods())
                if (m.getName().equals(leaf[0]) && m.getParameterCount() == a.length - 2) {
                    Object[] args = new Object[a.length - 2];
                    try { for (int i = 0; i < args.length; i++) args[i] = parse(m.getParameterTypes()[i], a[i + 2]); } catch (RuntimeException e) { continue; }
                    m.setAccessible(true);
                    Object r = m.invoke(o instanceof Class ? null : o, args);
                    return r instanceof int[] x ? Arrays.toString(x) : r instanceof float[] y ? Arrays.toString(y) : String.valueOf(r);
                }
        return "no such method";
    }
}
