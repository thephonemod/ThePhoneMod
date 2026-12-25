package dev.thephonemod.paper;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Stream;

final class OldPhones {
    // PixelPhone shop prices, refunded as coins
    private static final Map<String, Integer> PAID = Map.ofEntries(
        Map.entry("case_mint", 150), Map.entry("case_bubblegum", 150), Map.entry("case_sunset", 200), Map.entry("case_ocean", 200),
        Map.entry("case_lavender", 250), Map.entry("case_obsidian", 400), Map.entry("case_lava", 450), Map.entry("case_gold", 800),
        Map.entry("case_galaxy", 900), Map.entry("case_holo", 700), Map.entry("case_aurora", 650), Map.entry("case_lavalamp", 600),
        Map.entry("case_neongrid", 550), Map.entry("theme_sakura", 250), Map.entry("theme_ocean", 250), Map.entry("theme_forest", 250),
        Map.entry("theme_nether", 350), Map.entry("theme_aurora", 500)
    );

    private OldPhones() {
    }

    private static String b64(String s) {
        return Base64.getEncoder().encodeToString(s.getBytes(StandardCharsets.UTF_8));
    }

    private static String flat(String s) {
        return s.replaceAll("[\\t\\r\\n]", " ");
    }

    private static String str(JsonObject o, String key) {
        JsonElement e = o.get(key);
        return e != null && e.isJsonPrimitive() ? e.getAsString() : "";
    }

    private static JsonObject obj(JsonObject o, String key) {
        JsonElement e = o.get(key);
        return e != null && e.isJsonObject() ? e.getAsJsonObject() : new JsonObject();
    }

    static int write(Path old, Path userCache, Path to) throws IOException {
        Path saves = old.resolve("saves");
        Path moments = old.resolve("moments.json");
        Map<UUID, JsonObject> phones = new LinkedHashMap<>();
        Map<UUID, String> names = new LinkedHashMap<>();

        if (Files.isDirectory(saves)) {
            List<Path> files;
            try (Stream<Path> all = Files.list(saves)) {
                files = all.filter(p -> p.getFileName().toString().endsWith(".json")).sorted().toList();
            }

            for (Path f : files) {
                try {
                    String n = f.getFileName().toString();
                    UUID id = UUID.fromString(n.substring(0, n.length() - 5));
                    phones.put(id, obj(JsonParser.parseString(Files.readString(f, StandardCharsets.UTF_8)).getAsJsonObject(), "data"));
                } catch (RuntimeException ignored) {
                }
            }
        }

        JsonArray posts = new JsonArray();
        if (Files.isRegularFile(moments)) {
            try {
                JsonElement p = JsonParser.parseString(Files.readString(moments, StandardCharsets.UTF_8)).getAsJsonObject().get("posts");
                posts = p != null && p.isJsonArray() ? p.getAsJsonArray() : posts;
            } catch (RuntimeException ignored) {
            }
        }

        if (phones.isEmpty() && posts.isEmpty()) {
            return 0;
        }

        Map<UUID, String> cached = new LinkedHashMap<>();
        if (Files.isRegularFile(userCache)) {
            try {
                for (JsonElement e : JsonParser.parseString(Files.readString(userCache, StandardCharsets.UTF_8)).getAsJsonArray()) {
                    cached.put(UUID.fromString(str(e.getAsJsonObject(), "uuid")), str(e.getAsJsonObject(), "name"));
                }
            } catch (RuntimeException ignored) {
            }
        }

        List<String> out = new ArrayList<>();
        Map<UUID, Map<UUID, String>> contacts = new LinkedHashMap<>();

        phones.forEach((id, d) -> {
            JsonObject c = obj(d, "contacts");
            Map<UUID, String> mine = new LinkedHashMap<>();

            for (String part : (str(c, "list") + ";" + str(c, "sent")).split(";")) {
                String[] f = part.split(",");
                if (f.length >= 2) {
                    try {
                        mine.put(UUID.fromString(f[0].strip()), f[1].strip());
                    } catch (IllegalArgumentException ignored) {
                    }
                }
            }

            contacts.put(id, mine);
        });
        contacts.values().forEach(m -> m.forEach(names::putIfAbsent));

        for (JsonElement e : posts) {
            JsonObject p = e.getAsJsonObject();
            try {
                names.putIfAbsent(UUID.fromString(str(p, "a")), str(p, "n"));
            } catch (IllegalArgumentException ignored) {
            }
        }

        // Contacts who never had a phone here get added once they sign in
        Set<UUID> here = new LinkedHashSet<>(phones.keySet());
        for (JsonElement e : posts) {
            try {
                here.add(UUID.fromString(str(e.getAsJsonObject(), "a")));
            } catch (IllegalArgumentException ignored) {
            }
        }

        for (UUID id : here) {
            String n = cached.getOrDefault(id, names.getOrDefault(id, ""));
            if (!n.isEmpty()) {
                out.add("name\t" + id + "\t" + flat(n));
            }
        }

        contacts.forEach((id, m) -> m.forEach((o, n) -> out.add("contact\t" + id + "\t" + o + "\t" + flat(cached.getOrDefault(o, n)))));

        phones.forEach((id, d) -> {
            for (String b : str(obj(d, "contacts"), "blocked").split(";")) {
                try {
                    out.add("block\t" + id + "\t" + UUID.fromString(b.split(",")[0].strip()));
                } catch (IllegalArgumentException ignored) {
                }
            }
        });

        phones.forEach((id, d) -> obj(d, "groups").entrySet().forEach(e -> {
            String[] p = e.getValue().isJsonPrimitive() ? e.getValue().getAsString().split("\t", 2) : new String[0];
            if (p.length == 2) {
                Set<String> members = new LinkedHashSet<>();
                members.add(id.toString());

                for (String m : p[1].split(",")) {
                    try {
                        members.add(UUID.fromString(m.strip()).toString());
                    } catch (IllegalArgumentException ignored) {
                    }
                }

                UUID gid = UUID.nameUUIDFromBytes(("pixelphone:" + e.getKey()).getBytes(StandardCharsets.UTF_8));
                out.add("group\t" + gid + "\t" + id + "\t" + b64(flat(p[0])) + "\t" + String.join(",", members));
            }
        }));

        phones.forEach((id, d) -> {
            JsonObject w = obj(d, "wallet");
            long coins = 0L;

            try {
                coins = Long.parseLong(str(w, "coins").strip());
            } catch (NumberFormatException ignored) {
            }

            for (String o : new LinkedHashSet<>(List.of(str(w, "owned").split(",")))) {
                coins += PAID.getOrDefault(o.strip(), 0);
            }

            out.add("phone\t" + id + "\t" + Math.max(0L, Math.min(9_999_999L, coins)) + "\t" + b64(str(d, "notes")) + "\t" + b64(str(d, "waypoints")));
        });

        for (JsonElement e : posts) {
            JsonObject p = e.getAsJsonObject();
            StringBuilder img = new StringBuilder();
            if (p.get("img") instanceof JsonArray parts) {
                parts.forEach(x -> img.append(x.getAsString()));
            }

            List<String> likes = new ArrayList<>();
            if (p.get("likes") instanceof JsonArray l) {
                l.forEach(x -> likes.add(x.getAsString()));
            }

            out.add(
                "post\t" + str(p, "id") + "\t" + str(p, "a") + "\t" + str(p, "ts") + "\t" + b64(str(p, "cap")) + "\t" + String.join(",", likes) + "\t" + img
            );
            if (p.get("com") instanceof JsonArray com) {
                com.forEach(x -> {
                    JsonObject c = x.getAsJsonObject();
                    out.add("comment\t" + str(p, "id") + "\t" + str(c, "a") + "\t" + str(c, "ts") + "\t" + b64(str(c, "t")));
                });
            }
        }

        Files.createDirectories(to.getParent());
        Path tmp = to.resolveSibling(to.getFileName() + ".tmp");
        Files.write(tmp, out, StandardCharsets.UTF_8);
        Files.move(tmp, to, StandardCopyOption.REPLACE_EXISTING);
        return phones.size();
    }
}
