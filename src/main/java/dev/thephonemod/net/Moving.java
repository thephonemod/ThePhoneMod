package dev.thephonemod.net;

import dev.thephonemod.Config;
import dev.thephonemod.PhoneData;
import dev.thephonemod.ThePhoneMod;
import dev.thephonemod.Transfer;
import dev.thephonemod.compat.Compat;
import dev.thephonemod.proto.Proto;
import dev.thephonemod.ui.Notifications;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public final class Moving {
    private static final byte BRING = -21;
    private static final int MOST = 1000;
    private static Map<UUID, String> contacts = Map.of();
    private static Map<UUID, String> blocked = Map.of();
    private static List<Group> groups = List.of();
    private static byte[][] items;
    private static boolean first;
    private static long quietUntil;

    private record Group(UUID id, String name, UUID owner, Map<UUID, String> members) {
    }

    private Moving() {
    }

    private static String relay() {
        return ThePhoneMod.relay.relayFingerprint;
    }

    public static void onRelayReady() {
        contacts = Map.of();
        blocked = Map.of();
        groups = List.of();
        items = null;
        first = !Config.movedTo.contains(relay());
        if (!first) {
            return;
        }

        quietUntil = System.currentTimeMillis() + 8000L;
        PhoneData d = ThePhoneMod.data;
        Map<UUID, String> c = new LinkedHashMap<>();
        d.contacts.values().stream().filter(PhoneData.Contact::addedByMe).limit(MOST).forEach(x -> c.put(x.id, x.name));
        Map<UUID, String> b = new LinkedHashMap<>();
        d.blocked.entrySet().stream().limit(MOST).forEach(e -> {
            b.put(e.getKey(), e.getValue());
            d.remember(e.getKey(), e.getValue());
        });
        List<Group> g = new ArrayList<>();
        UUID me = Compat.myId();
        d.groups.values().stream().filter(x -> x.members.containsKey(me) && x.members.size() <= 64).limit(100)
            .forEach(x -> g.add(new Group(x.id, x.name, x.owner, new LinkedHashMap<>(x.members))));
        contacts = c;
        blocked = b;
        groups = g;
        items = CosmeticGrants.current();
    }

    public static boolean quiet() {
        return System.currentTimeMillis() < quietUntil;
    }

    public static void onFrame(Proto.Reader r) throws IOException {
        int kind = r.i();
        if (kind == 1) {
            if (r.z()) {
                int coins = r.i();
                Transfer.oldPhone(coins, new String(r.b(), StandardCharsets.UTF_8), new String(r.b(), StandardCharsets.UTF_8));
            }

            Proto.Writer w = Proto.w().i(1);
            people(w, first ? contacts : Map.of());
            people(w, first ? blocked : Map.of());
            List<Group> bring = first ? groups : List.of();
            w.i(bring.size());

            for (Group g : bring) {
                w.u(g.id()).s(g.name()).u(g.owner());
                people(w, g.members());
            }

            boolean has = first && items != null;
            ThePhoneMod.relay.send(BRING, w.b(has ? items[0] : new byte[0]).b(has ? items[1] : new byte[0]).done());
        } else if (kind == 2) {
            int added = r.i();
            int later = r.i();
            int inGroups = r.i();
            int blocks = r.i();
            quietUntil = Math.min(quietUntil, System.currentTimeMillis() + 1500L);
            if (first) {
                first = false;
                Config.movedTo.add(relay());
                Config.save();
                ThePhoneMod.LOG.info("The Phone Mod: moved in at this relay: {} contacts now, {} once they're here, {} groups, {} blocked", added, later, inGroups, blocks);
                if (added + later + inGroups > 0) {
                    String what = count(added + later, "contact") + (inGroups > 0 ? (added + later > 0 ? " and " : "") + count(inGroups, "group") : "") + " came along";
                    ThePhoneMod.ui()
                        .notifications
                        .post(
                            Notifications.Kind.SYSTEM,
                            "You're on the new relay",
                            what + (later > 0 ? ". " + later + " of them still need" + (later == 1 ? "s" : "") + " the update" : ""),
                            "contacts"
                        );
                }
            }
        }
    }

    private static String count(int n, String what) {
        return n == 0 ? "" : n + " " + what + (n == 1 ? "" : "s");
    }

    private static void people(Proto.Writer w, Map<UUID, String> who) {
        w.i(who.size());
        who.forEach((id, name) -> w.u(id).s(name));
    }
}
