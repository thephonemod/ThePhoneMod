package dev.thephonemod.media;

import dev.thephonemod.Config;
import dev.thephonemod.ThePhoneMod;
import dev.thephonemod.compat.Compat;
import dev.thephonemod.proto.Proto;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.Ellipse2D.Float;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpClient.Redirect;
import java.net.http.HttpResponse.BodyHandlers;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Duration;
import java.util.Base64;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import javax.imageio.ImageIO;
import net.minecraft.client.Minecraft;

public final class Avatars {
    public static final int SIZE = 64;
    private static final long HEAD_MAX_AGE_MS = 86400000L;
    private static final long RETRY_MS = 600000L;
    private static final ExecutorService io = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "The Phone Mod avatars");
        t.setDaemon(true);
        return t;
    });
    private static final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(8L)).followRedirects(Redirect.NEVER).build();
    private static final Pattern VALUE = Pattern.compile("\"value\"\\s*:\\s*\"([A-Za-z0-9+/=]+)\"");
    private static final Pattern SKIN_URL = Pattern.compile(
        "\"SKIN\"\\s*:\\s*\\{[^}]*?\"url\"\\s*:\\s*\"(https?://textures\\.minecraft\\.net/texture/[0-9a-f]{20,80})\""
    );
    private static final Map<UUID, Images.LiveTexture> textures = new HashMap<>();
    private static final Map<UUID, Long> missing = new HashMap<>();
    private static final Set<UUID> loading = new HashSet<>();
    private static final Set<UUID> askedRelay = new HashSet<>();
    private static int texCounter;

    private Avatars() {
    }

    private static Path dir() {
        return Config.dataDir().resolve("avatars");
    }

    private static Path pictureFile(UUID id) {
        return dir().resolve(id + ".png");
    }

    private static Path headFile(UUID id) {
        return dir().resolve("heads").resolve(id + ".png");
    }

    private static Path mineFile() {
        return Config.dataDir().resolve("my-avatar.png");
    }

    public static boolean hasCustom() {
        return Files.exists(mineFile());
    }

    public static Images.LiveTexture texture(UUID id) {
        Images.LiveTexture t = textures.get(id);
        if (t != null) {
            return t.prepare() ? t : null;
        }

        Long gone = missing.get(id);
        if (gone != null && System.currentTimeMillis() - gone < 600000L) {
            return null;
        }

        if (!loading.add(id)) {
            return null;
        }

        boolean me = id.equals(Compat.myId());
        if (!me && askedRelay.add(id) && ThePhoneMod.relay != null && ThePhoneMod.relay.online()) {
            ThePhoneMod.relay.send((byte)30, Proto.w().u(id).done());
        }

        io.execute(() -> {
            BufferedImage img = null;

            try {
                img = load(id, me);
            } catch (Exception e) {
                ThePhoneMod.LOG.debug("No picture for {}: {}", id, e.toString());
            }

            BufferedImage round = img == null ? null : round(img);
            Images.LiveTexture tex = round == null ? null : new Images.LiveTexture("avatar/" + nextId(), false, true);
            if (tex != null) {
                tex.set(round);
            }

            Minecraft.getInstance().execute(() -> {
                loading.remove(id);
                if (tex == null) {
                    missing.put(id, System.currentTimeMillis());
                } else {
                    Images.LiveTexture old = textures.put(id, tex);
                    if (old != null) {
                        old.clear();
                    }

                    missing.remove(id);
                }
            });
        });
        return null;
    }

    private static synchronized int nextId() {
        return texCounter++;
    }

    private static BufferedImage load(UUID id, boolean me) throws Exception {
        Path pic = me ? mineFile() : pictureFile(id);
        if (Files.exists(pic)) {
            return Images.read(pic);
        } else {
            return !Config.headAvatars ? null : head(id);
        }
    }

    private static BufferedImage head(UUID id) throws Exception {
        Path cache = headFile(id);
        if (Files.exists(cache) && System.currentTimeMillis() - Files.getLastModifiedTime(cache).toMillis() < 86400000L) {
            return Images.read(cache);
        }

        String undashed = id.toString().replace("-", "");
        HttpResponse<String> profile = http.send(
            HttpRequest.newBuilder(URI.create("https://sessionserver.mojang.com/session/minecraft/profile/" + undashed))
                .timeout(Duration.ofSeconds(8L))
                .GET()
                .build(),
            BodyHandlers.ofString()
        );
        if (profile.statusCode() != 200) {
            return Files.exists(cache) ? Images.read(cache) : null;
        }

        Matcher v = VALUE.matcher(profile.body());
        if (!v.find()) {
            return null;
        }

        String textures = new String(Base64.getDecoder().decode(v.group(1)), StandardCharsets.UTF_8);
        Matcher u = SKIN_URL.matcher(textures);
        if (!u.find()) {
            return null;
        }

        String url = u.group(1).replaceFirst("^http://", "https://");
        HttpResponse<byte[]> skin = http.send(HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofSeconds(8L)).GET().build(), BodyHandlers.ofByteArray());
        if (skin.statusCode() == 200 && skin.body().length <= 262144) {
            BufferedImage s = Images.decode(skin.body());
            if (s.getWidth() == 64 && (s.getHeight() == 64 || s.getHeight() == 32)) {
                BufferedImage face = new BufferedImage(8, 8, 2);

                for (int y = 0; y < 8; y++) {
                    for (int x = 0; x < 8; x++) {
                        int base = s.getRGB(8 + x, 8 + y) | 0xFF000000;
                        int hat = s.getRGB(40 + x, 8 + y);
                        face.setRGB(x, y, hat >>> 24 > 127 ? hat | 0xFF000000 : base);
                    }
                }

                BufferedImage big = new BufferedImage(64, 64, 2);
                Graphics2D g = big.createGraphics();
                g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
                g.drawImage(face, 0, 0, 64, 64, null);
                g.dispose();
                Files.createDirectories(cache.getParent());
                ImageIO.write(big, "png", cache.toFile());
                return big;
            } else {
                return null;
            }
        } else {
            return null;
        }
    }

    static BufferedImage round(BufferedImage src) {
        int side = Math.min(src.getWidth(), src.getHeight());
        BufferedImage sq = src.getSubimage((src.getWidth() - side) / 2, (src.getHeight() - side) / 2, side, side);
        BufferedImage out = new BufferedImage(64, 64, 2);
        Graphics2D g = out.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(
            RenderingHints.KEY_INTERPOLATION, side <= 16 ? RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR : RenderingHints.VALUE_INTERPOLATION_BILINEAR
        );
        g.setClip(new Float(0.0F, 0.0F, 64.0F, 64.0F));
        g.drawImage(sq, 0, 0, 64, 64, null);
        g.dispose();
        return out;
    }

    public static void onAvatar(UUID id, byte[] png) {
        try {
            Path f = pictureFile(id);
            if (png.length == 0) {
                Files.deleteIfExists(f);
            } else {
                Images.check(png);
                Files.createDirectories(f.getParent());
                Path tmp = f.resolveSibling(id + ".tmp");
                Files.write(tmp, png);
                Files.move(tmp, f, StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (Exception e) {
            ThePhoneMod.LOG.debug("Ignored a profile picture: {}", e.toString());
            return;
        }

        Minecraft.getInstance().execute(() -> forget(id));
    }

    public static void forget(UUID id) {
        Images.LiveTexture t = textures.remove(id);
        if (t != null) {
            t.clear();
        }

        missing.remove(id);
    }

    public static void forgetAll() {
        for (Images.LiveTexture t : textures.values()) {
            t.clear();
        }

        textures.clear();
        missing.clear();
    }

    public static void setMine(BufferedImage src) throws Exception {
        BufferedImage r = round(src);
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ImageIO.write(r, "png", out);
        byte[] png = out.toByteArray();
        Files.createDirectories(mineFile().getParent());
        Files.write(mineFile(), png);
        sendMine();
        UUID me = Compat.myId();
        Minecraft.getInstance().execute(() -> forget(me));
    }

    public static void clearMine() {
        try {
            Files.deleteIfExists(mineFile());
        } catch (Exception ignored) {
        }

        if (ThePhoneMod.relay.online()) {
            ThePhoneMod.relay.send((byte)29, Proto.w().b(new byte[0]).done());
        }

        forget(Compat.myId());
    }

    public static void sendMine() {
        if (ThePhoneMod.relay != null && ThePhoneMod.relay.online()) {
            try {
                byte[] png = Files.exists(mineFile()) ? Files.readAllBytes(mineFile()) : new byte[0];
                if (png.length <= 32768) {
                    ThePhoneMod.relay.send((byte)29, Proto.w().b(png).done());
                }
            } catch (Exception e) {
                ThePhoneMod.LOG.debug("Could not send my picture: {}", e.toString());
            }
        }
    }

    public static void onRelayReady() {
        askedRelay.clear();
        sendMine();
    }

    public static boolean debugLoaded(UUID id) {
        return textures.containsKey(id);
    }
}
