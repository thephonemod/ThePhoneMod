package dev.thephonemod.net;

import dev.thephonemod.Config;
import dev.thephonemod.HandPhone;
import dev.thephonemod.ThePhoneMod;
import dev.thephonemod.compat.Compat;
import dev.thephonemod.compat.BlockArt;
import dev.thephonemod.games.CaseDesign;
import dev.thephonemod.games.Cases;
import dev.thephonemod.games.Cosmetics;
import dev.thephonemod.media.Capture;
import dev.thephonemod.proto.Proto;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ServerData;

public final class PhoneLooks {
    private static final Map<UUID, Look> others = new ConcurrentHashMap<>();
    private static byte[] sentWorld;
    private static byte[] sentLook;
    private static boolean sentAny;
    private static long lastSend;
    public static volatile byte[] debugWorld;
    public static volatile UUID debugShowOther;
    public static volatile UUID debugSelfAs;
    public static volatile boolean debugMineOut;

    private PhoneLooks() {
    }

    public static boolean myPhoneOut() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null || !Config.showPhoneToOthers) {
            return false;
        } else {
            return Compat.phoneOpen() ? true : HandPhone.out && !HandPhone.away && HandPhone.holdable() && HandPhone.canHoldOut();
        }
    }

    public static Look mine() {
        return new Look(
            Cases.worn(),
            Cases.finish(),
            Cosmetics.equipped(Cosmetics.Slot.CHARM),
            Cosmetics.secondCharm(),
            Config.num("strap", 0),
            Config.num("strap2", 1),
            Cosmetics.equipped(Cosmetics.Slot.TOPPER)
        );
    }

    public static Look lookFor(UUID player) {
        if (player == null) {
            return null;
        }

        UUID me = Compat.myId();
        if (player.equals(me) || debugSelfAs != null && player.equals(debugSelfAs)) {
            if (Capture.selfiePass) {
                return null;
            } else if (debugShowOther != null) {
                return others.get(debugShowOther);
            } else {
                return !myPhoneOut() && !debugMineOut ? null : mine();
            }
        } else {
            return others.get(player);
        }
    }

    public static void tick() {
        if (!ThePhoneMod.relay.online()) {
            sentAny = false;
        } else {
            long now = System.currentTimeMillis();
            if (now - lastSend >= 400L) {
                byte[] look = myPhoneOut() ? encode(mine()) : new byte[0];
                byte[] world = worldKey();
                if (sentAny && Arrays.equals(world, sentWorld)) {
                    if (!Arrays.equals(look, sentLook)) {
                        ThePhoneMod.relay.send((byte)-13, Proto.w().b(look).done());
                        sentLook = look;
                        lastSend = now;
                    }
                } else {
                    if (!Arrays.equals(world, sentWorld)) {
                        others.clear();
                    }

                    if (world.length > 0 && look.length > 0 && !Arrays.equals(look, sentLook)) {
                        ThePhoneMod.relay.send((byte)-13, Proto.w().b(look).done());
                        sentLook = look;
                    }

                    ThePhoneMod.relay.send((byte)-12, Proto.w().b(world).done());
                    sentWorld = world;
                    sentAny = true;
                    lastSend = now;
                }
            }
        }
    }

    public static void onRelayReady() {
        sentAny = false;
        sentWorld = null;
        sentLook = null;
        others.clear();
    }

    static byte[] worldKey() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level != null && !mc.hasSingleplayerServer()) {
            ServerData server = mc.getCurrentServer();
            if (server != null && server.ip != null) {
                String addr = server.ip.trim().toLowerCase(Locale.ROOT);
                if (addr.endsWith(":25565")) {
                    addr = addr.substring(0, addr.length() - 6);
                }

                return Proto.Secure.sha256(("phonelink-world|" + addr).getBytes(StandardCharsets.UTF_8));
            } else {
                return new byte[0];
            }
        } else {
            return debugWorld != null && mc.level != null ? debugWorld : new byte[0];
        }
    }

    // The first part is what older phones read: it shows the nearest case it knows. Everything new comes after it, where
    // older versions stop reading.
    public static byte[] encode(Look l) {
        Proto.Writer w = Proto.w().i(1);
        CaseDesign d = l.design();
        if (d == null) {
            w.s("").i(0).i(0);
        } else {
            int second = CaseDesign.average(d.mix() == CaseDesign.Mix.PLAIN ? d.main() : d.second());
            Cosmetics.Item fx = d.main().startsWith("fx:") ? CaseDesign.fx(d.main()) : null;
            w.s(d.oldId()).i(CaseDesign.average(d.main())).i(fx != null && d.mix() == CaseDesign.Mix.PLAIN ? fx.accent() : second);
        }

        old(w, l.charm());
        old(w, l.topper());
        w.i(d == null || !d.main().startsWith("fx:") ? 0 : CaseDesign.fade(d.main()));
        byte[][] g = needsGrant(l) ? CosmeticGrants.current() : null;
        w.b(g == null ? new byte[0] : g[0]).b(g == null ? new byte[0] : g[1]);
        w.s(d == null ? "" : d.encode()).s(l.finish());
        item(w, l.charm());
        item(w, l.charm2());
        w.i(l.strap()).i(l.strap2());
        return w.done();
    }

    private static boolean needsGrant(Look l) {
        return signature(l.charm()) || signature(l.charm2()) || signature(l.topper())
            || l.design() != null && (signature(fx(l.design().main())) || signature(fx(l.design().second())) || signature(fx(l.design().trim())));
    }

    private static boolean signature(Cosmetics.Item i) {
        return Cosmetics.signature(i);
    }

    private static Cosmetics.Item fx(String material) {
        return material.startsWith("fx:") ? CaseDesign.fx(material) : null;
    }

    private static void item(Proto.Writer w, Cosmetics.Item i) {
        w.s(i == null ? "" : i.id()).i(i == null ? 0 : i.color()).i(i == null ? 0 : i.accent());
    }

    // Pixel charms are new; older versions get the shape that looks most like them
    private static void old(Proto.Writer w, Cosmetics.Item i) {
        if (i != null && i.shape() == Cosmetics.Shape.PIXEL) {
            String id = switch (i.id()) {
                case "pix_heart", "pix_cherry" -> "charm_heart";
                case "pix_star" -> "charm_star";
                case "pix_gem", "pix_snowflake" -> "charm_gem";
                default -> "charm_cube";
            };
            w.s(id).i(i.color()).i(i.accent());
        } else {
            item(w, i);
        }
    }

    public static void onFrame(Proto.Reader r) throws IOException {
        UUID who = r.u();
        byte[] look = r.b();
        Look l = look.length == 0
            ? null
            : decode(who, look, null);
        if (l == null) {
            others.remove(who);
        } else {
            others.put(who, l);
        }
    }

    public static Look decode(UUID who, byte[] look, byte[] issuer) {
        try {
            Proto.Reader r = new Proto.Frame((byte)0, look).reader();
            if (r.i() != 1) {
                return null;
            }

            String[] ids = new String[3];
            int[][] colors = new int[3][2];

            for (int k = 0; k < 3; k++) {
                ids[k] = r.s();
                colors[k][0] = r.i();
                colors[k][1] = r.i();
            }

            int fade = Math.floorMod(r.i(), 3);
            byte[] grant = r.b();
            byte[] sig = r.b();
            Object g = grant.length == 0 ? null : issuer == null ? CosmeticGrants.acceptAny(grant, sig, who) : CosmeticGrants.accept(grant, sig, issuer, who);
            Cosmetics.Item topper = check(ids[2], colors[2][0], colors[2][1], Cosmetics.Slot.TOPPER, g);
            if (!r.more()) {
                Cosmetics.Item c = check(ids[0], colors[0][0], colors[0][1], Cosmetics.Slot.CASE, g);
                CaseDesign d = null;
                if (c != null) {
                    d = Cases.fromOld(c);
                    if (Cosmetics.customizable(c)) {
                        d = d.withMain(CaseDesign.colored(c.id(), c.color(), c.accent(), fade));
                    }
                }

                return new Look(d, OLD_FINISH, check(ids[1], colors[1][0], colors[1][1], Cosmetics.Slot.CHARM, g), null, 2, 2, topper);
            }

            String text = r.s();
            CaseDesign d = text.isEmpty() ? null : CaseDesign.decode(text);
            if (d != null) {
                d = d.withMain(allowed(d.main(), g)).withSecond(allowed(d.second(), g)).withTrim(allowed(d.trim(), g));
            }

            String finish = r.s();
            Cosmetics.Item one = check(r.s(), r.i(), r.i(), Cosmetics.Slot.CHARM, g);
            Cosmetics.Item two = check(r.s(), r.i(), r.i(), Cosmetics.Slot.CHARM, g);
            return new Look(d, BlockArt.okName(finish) ? finish : OLD_FINISH, one, two, r.i(), r.i(), topper);
        } catch (IOException | RuntimeException e) {
            return null;
        }
    }

    private static final String OLD_FINISH = "black_concrete";

    private static boolean granted(Cosmetics.Item base, Object grant) {
        return !Cosmetics.signature(base) || grant != null && CosmeticGrants.accepted(grant, base.id()) && CosmeticGrants.fresh(grant);
    }

    private static Cosmetics.Item check(String id, int color, int accent, Cosmetics.Slot slot, Object grant) {
        Cosmetics.Item base = id.isEmpty() ? null : Cosmetics.original(id);
        if (base == null || base.slot() != slot || !granted(base, grant)) {
            return null;
        }

        return Cosmetics.customizable(base)
            ? new Cosmetics.Item(base.id(), base.name(), base.slot(), base.shape(), color | 0xFF000000, accent | 0xFF000000, base.price(), base.goal())
            : base;
    }

    private static String allowed(String material, Object grant) {
        Cosmetics.Item i = fx(material);
        return i != null && !granted(i, grant) ? OLD_FINISH : material;
    }

    public static Look debugOther(UUID who) {
        return others.get(who);
    }

    public static int debugCount() {
        return others.size();
    }

    public record Look(CaseDesign design, String finish, Cosmetics.Item charm, Cosmetics.Item charm2, int strap, int strap2, Cosmetics.Item topper) {
    }
}
