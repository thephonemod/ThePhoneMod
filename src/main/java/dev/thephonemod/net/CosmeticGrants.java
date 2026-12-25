package dev.thephonemod.net;

import dev.thephonemod.Config;
import dev.thephonemod.ThePhoneMod;
import dev.thephonemod.compat.Compat;
import dev.thephonemod.proto.Proto;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

public final class CosmeticGrants {
    public static final long KEEP_MS = 1209600000L;
    private static volatile Grant current;
    private static volatile byte[][] currentBytes;
    public static volatile byte[][] debugLast;
    private static boolean loaded;

    private CosmeticGrants() {
    }

    private static Path file() {
        return Config.dataDir().resolve("cosmetics-grant.bin");
    }

    public static boolean has(String id) {
        load();
        Grant g = current;
        if (g != null && g.items().contains(id)) {
            UUID me = Compat.myId();
            return me != null && me.equals(g.to()) && System.currentTimeMillis() - g.issued() < 1209600000L;
        } else {
            return false;
        }
    }

    public static Set<String> items() {
        load();
        Grant g = current;
        UUID me = Compat.myId();
        return g != null && me != null && me.equals(g.to()) && System.currentTimeMillis() - g.issued() < 1209600000L
            ? Collections.unmodifiableSet(g.items())
            : Set.of();
    }

    public static void onFrame(Proto.Reader r) throws IOException {
        byte[] grant = r.b();
        byte[] sig = r.b();
        debugLast = new byte[][]{grant, sig};
        load();

        for (byte[] issuer : Relays.issuers()) {
            if (Proto.Secure.fingerprint(issuer).equals(ThePhoneMod.relay.relayFingerprint)) {
                Grant g = accept(grant, sig, issuer, Compat.myId());
                if (g != null) {
                    Grant old = current;
                    if (old == null || !old.to().equals(g.to()) || old.issued() <= g.issued()) {
                        current = g;
                        currentBytes = new byte[][]{grant, sig};
                        save(grant, sig);
                    }
                }
            }
        }
    }

    public static Grant acceptAny(byte[] grant, byte[] sig, UUID who) {
        for (byte[] issuer : Relays.issuers()) {
            Grant g = accept(grant, sig, issuer, who);
            if (g != null) {
                return g;
            }
        }

        return null;
    }

    public static Grant accept(byte[] grant, byte[] sig, byte[] issuer, UUID me) {
        if (grant == null || grant.length > 4096 || me == null) {
            return null;
        }

        if (!Proto.Secure.verifyCosmetics(issuer, grant, sig)) {
            return null;
        }

        try {
            Proto.Reader r = new Proto.Frame((byte)0, grant).reader();
            if (!"phonelink-cosmetics".equals(r.s())) {
                return null;
            }

            UUID to = r.u();
            long issued = r.l();
            int n = r.i();
            if (to.equals(me) && n >= 0 && n <= 64) {
                List<String> known = Proto.signatureItems();
                Set<String> items = new LinkedHashSet<>();

                for (int i = 0; i < n; i++) {
                    String id = r.s();
                    if (known.contains(id)) {
                        items.add(id);
                    }
                }

                return new Grant(to, issued, items);
            } else {
                return null;
            }
        } catch (IOException | RuntimeException e) {
            return null;
        }
    }

    public static byte[][] current() {
        load();
        Grant g = current;
        UUID me = Compat.myId();
        return g != null && me != null && me.equals(g.to()) ? currentBytes : null;
    }

    public static boolean fresh(Object g) {
        return g instanceof Grant gr && System.currentTimeMillis() - gr.issued() < 1209600000L;
    }

    public static boolean accepted(Object g, String item) {
        return g instanceof Grant gr && gr.items().contains(item);
    }

    private static synchronized void load() {
        if (!loaded) {
            loaded = true;

            try {
                if (!Files.exists(file())) {
                    return;
                }

                DataInputStream in = new DataInputStream(new ByteArrayInputStream(Files.readAllBytes(file())));
                byte[] grant = new byte[Math.min(4096, in.readInt())];
                in.readFully(grant);
                byte[] sig = new byte[Math.min(64, in.readInt())];
                in.readFully(sig);
                current = acceptAny(grant, sig, Compat.myId());
                if (current != null) {
                    currentBytes = new byte[][]{grant, sig};
                }
            } catch (IOException | RuntimeException e) {
                current = null;
            }
        }
    }

    private static void save(byte[] grant, byte[] sig) {
        try {
            ByteArrayOutputStream b = new ByteArrayOutputStream();
            DataOutputStream out = new DataOutputStream(b);
            out.writeInt(grant.length);
            out.write(grant);
            out.writeInt(sig.length);
            out.write(sig);
            Files.createDirectories(file().getParent());
            Files.write(file(), b.toByteArray());
        } catch (IOException e) {
            ThePhoneMod.LOG.warn("The Phone Mod: couldn't keep the cosmetics grant", e);
        }
    }

    public static void debugForget() {
        current = null;
        loaded = true;
    }

    public static boolean debugUse(byte[] grant, byte[] sig, byte[] testIssuer) {
        UUID me = Compat.myId();
        if (me != null && me.version() == 3 && System.getProperty("thephonemod.selftest") != null) {
            Grant g = accept(grant, sig, testIssuer, me);
            if (g == null) {
                return false;
            }

            current = g;
            currentBytes = new byte[][]{grant, sig};
            loaded = true;
            return true;
        } else {
            return false;
        }
    }

    private record Grant(UUID to, long issued, Set<String> items) {
    }
}
