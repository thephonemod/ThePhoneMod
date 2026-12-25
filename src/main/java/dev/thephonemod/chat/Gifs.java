package dev.thephonemod.chat;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dev.thephonemod.media.Images;
import dev.thephonemod.net.Google;
import dev.thephonemod.net.Web;
import java.awt.AlphaComposite;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;
import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.metadata.IIOMetadata;
import javax.imageio.stream.ImageInputStream;
import org.w3c.dom.Node;

public final class Gifs {
    public static volatile List<Result> results = List.of();
    public static volatile String status = "";
    private static long searchId;
    private static final Map<String, Anim> cache = new LinkedHashMap<String, Anim>(32, 0.75F, true) {
        @Override
        protected boolean removeEldestEntry(Entry<String, Anim> e) {
            if (this.size() > 40) {
                e.getValue().texture.clear();
                return true;
            } else {
                return false;
            }
        }
    };

    private Gifs() {
    }

    public static boolean offered() {
        return Google.klipyOffered;
    }

    public static void search(String q) {
        long id = ++searchId;
        status = "Searching...";
        results = List.of();
        Google.klipy(q, reply -> {
            if (id == searchId) {
                if (!reply.ok()) {
                    status = reply.status() == 0 ? reply.body() : "KLIPY said no (" + reply.status() + ")";
                } else {
                    try {
                        List<Result> r = parse(Web.json(reply.body()));
                        results = r;
                        status = r.isEmpty() ? "No GIFs found" : "";
                    } catch (Exception e) {
                        status = "Couldn't read KLIPY's answer";
                    }
                }
            }
        });
    }

    public static List<Result> parse(JsonElement root) {
        JsonArray items = biggestArray(root, null);
        List<Result> out = new ArrayList<>();
        if (items == null) {
            return out;
        }

        for (JsonElement e : items) {
            if (e.isJsonObject()) {
                JsonObject o = e.getAsJsonObject();
                if (!o.has("type") || !o.get("type").isJsonPrimitive() || !"ad".equals(o.get("type").getAsString())) {
                    List<int[]> sizes = new ArrayList<>();
                    List<String> urls = new ArrayList<>();
                    collectGifs(e, urls, sizes);
                    if (!urls.isEmpty()) {
                        int pick = -1;
                        int send = -1;

                        for (int i = 0; i < urls.size(); i++) {
                            int w = sizes.get(i)[0];
                            if (w >= 100 && (pick < 0 || w < sizes.get(pick)[0])) {
                                pick = i;
                            }

                            if (w <= 260 && (send < 0 || w > sizes.get(send)[0])) {
                                send = i;
                            }
                        }

                        if (pick < 0) {
                            pick = 0;
                        }

                        if (send < 0) {
                            send = pick;
                        }

                        out.add(new Result(urls.get(pick), urls.get(send), Math.max(1, sizes.get(send)[0]), Math.max(1, sizes.get(send)[1])));
                    }
                }
            }
        }

        return out;
    }

    private static JsonArray biggestArray(JsonElement e, JsonArray best) {
        if (e.isJsonArray()) {
            JsonArray a = e.getAsJsonArray();
            int objs = 0;

            for (JsonElement x : a) {
                if (x.isJsonObject()) {
                    objs++;
                }
            }

            if (objs > 0 && (best == null || objs > best.size())) {
                best = a;
            }

            for (JsonElement x : a) {
                best = biggestArray(x, best);
            }
        } else if (e.isJsonObject()) {
            for (Entry<String, JsonElement> m : e.getAsJsonObject().entrySet()) {
                best = biggestArray(m.getValue(), best);
            }
        }

        return best;
    }

    private static void collectGifs(JsonElement e, List<String> urls, List<int[]> sizes) {
        if (e.isJsonObject()) {
            JsonObject o = e.getAsJsonObject();
            JsonElement u = o.get("url");
            if (u != null && u.isJsonPrimitive()) {
                String url = u.getAsString();
                if (url.toLowerCase().contains(".gif") && Rich.allowedGif(url)) {
                    urls.add(url);
                    sizes.add(new int[]{num(o, "width"), num(o, "height")});
                }
            }

            for (Entry<String, JsonElement> m : o.entrySet()) {
                if (!m.getKey().equals("url")) {
                    collectGifs(m.getValue(), urls, sizes);
                }
            }
        } else {
            if (e.isJsonArray()) {
                for (JsonElement x : e.getAsJsonArray()) {
                    collectGifs(x, urls, sizes);
                }
            }
        }
    }

    private static int num(JsonObject o, String k) {
        try {
            return o.has(k) ? o.get(k).getAsInt() : 0;
        } catch (Exception e) {
            return 0;
        }
    }

    public static synchronized Anim anim(String url) {
        Anim a = cache.get(url);
        if (a != null) {
            return a;
        } else {
            Anim n = new Anim(url);
            cache.put(url, n);
            if (!Rich.allowedGif(url)) {
                n.failed = true;
                return n;
            } else {
                Web.bytes(url, 6000000, data -> {
                    if (data == null) {
                        n.failed = true;
                    } else {
                        try {
                            decode(n, data, 200);
                        } catch (Exception e) {
                            n.failed = true;
                        }
                    }
                });
                return n;
            }
        }
    }

    static void decode(Anim a, byte[] data, int maxW) throws Exception {
        try (ImageInputStream in = ImageIO.createImageInputStream(new ByteArrayInputStream(data))) {
            Iterator<ImageReader> it = ImageIO.getImageReadersByFormatName("gif");
            if (!it.hasNext()) {
                throw new IllegalStateException("no GIF reader");
            }

            ImageReader r = it.next();
            r.setInput(in, false);
            int n = Math.min(r.getNumImages(true), 120);
            int cw = r.getWidth(0);
            int ch = r.getHeight(0);
            IIOMetadata sm = r.getStreamMetadata();
            if (sm != null) {
                Node lsd = find(sm.getAsTree("javax_imageio_gif_stream_1.0"), "LogicalScreenDescriptor");
                if (lsd != null) {
                    cw = Math.max(cw, intAttr(lsd, "logicalScreenWidth", cw));
                    ch = Math.max(ch, intAttr(lsd, "logicalScreenHeight", ch));
                }
            }

            float scale = Math.min(1.0F, (float)maxW / cw);
            int w = Math.max(1, Math.round(cw * scale));
            int h = Math.max(1, Math.round(ch * scale));
            BufferedImage canvas = new BufferedImage(cw, ch, 2);
            Graphics2D g = canvas.createGraphics();
            int[][] frames = new int[n][];
            int[] delays = new int[n];
            int total = 0;

            for (int i = 0; i < n; i++) {
                BufferedImage f = r.read(i);
                Node tree = r.getImageMetadata(i).getAsTree("javax_imageio_gif_image_1.0");
                Node desc = find(tree, "ImageDescriptor");
                Node gce = find(tree, "GraphicControlExtension");
                int x = desc == null ? 0 : intAttr(desc, "imageLeftPosition", 0);
                int y = desc == null ? 0 : intAttr(desc, "imageTopPosition", 0);
                String disposal = gce == null ? "none" : gce.getAttributes().getNamedItem("disposalMethod").getNodeValue();
                int delay = gce == null ? 10 : intAttr(gce, "delayTime", 10);
                BufferedImage before = disposal.equals("restoreToPrevious") ? copy(canvas) : null;
                g.drawImage(f, x, y, null);
                BufferedImage small = new BufferedImage(w, h, 2);
                Graphics2D sg = small.createGraphics();
                sg.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
                sg.drawImage(canvas, 0, 0, w, h, null);
                sg.dispose();
                frames[i] = small.getRGB(0, 0, w, h, null, 0, w);
                delays[i] = Math.max(20, delay * 10);
                total += delays[i];
                if (disposal.equals("restoreToBackgroundColor")) {
                    g.setComposite(AlphaComposite.Clear);
                    g.fillRect(x, y, f.getWidth(), f.getHeight());
                    g.setComposite(AlphaComposite.SrcOver);
                } else if (before != null) {
                    g.setComposite(AlphaComposite.Src);
                    g.drawImage(before, 0, 0, null);
                    g.setComposite(AlphaComposite.SrcOver);
                }
            }

            g.dispose();
            r.dispose();
            a.width = w;
            a.height = h;
            a.delays = delays;
            a.total = total;
            a.frames = frames;
        }
    }

    private static BufferedImage copy(BufferedImage b) {
        BufferedImage c = new BufferedImage(b.getWidth(), b.getHeight(), 2);
        Graphics2D g = c.createGraphics();
        g.drawImage(b, 0, 0, null);
        g.dispose();
        return c;
    }

    private static Node find(Node n, String name) {
        if (n.getNodeName().equals(name)) {
            return n;
        }

        for (Node c = n.getFirstChild(); c != null; c = c.getNextSibling()) {
            Node f = find(c, name);
            if (f != null) {
                return f;
            }
        }

        return null;
    }

    private static int intAttr(Node n, String a, int fallback) {
        Node v = n.getAttributes().getNamedItem(a);

        try {
            return v == null ? fallback : Integer.parseInt(v.getNodeValue());
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    public static Anim debugAnim(String key, byte[] gif) throws Exception {
        Anim a = new Anim(key);
        decode(a, gif, 200);
        synchronized (Gifs.class) {
            cache.put(key, a);
            return a;
        }
    }

    public static final class Anim {
        public final Images.LiveTexture texture;
        volatile int[][] frames;
        volatile int[] delays;
        public volatile int width;
        public volatile int height;
        volatile boolean failed;
        private int shown = -1;
        private int total;

        Anim(String key) {
            this.texture = new Images.LiveTexture("gif/" + Integer.toHexString(key.hashCode()), true);
        }

        public boolean prepare() {
            int[][] f = this.frames;
            if (f != null && f.length != 0) {
                int t = (int)(System.currentTimeMillis() % Math.max(1, this.total));
                int i = 0;

                while (i < f.length - 1 && t >= this.delays[i]) {
                    t -= this.delays[i++];
                }

                if (i != this.shown) {
                    this.shown = i;
                    this.texture.setArgb((int[])f[i].clone(), this.width, this.height);
                }

                return this.texture.prepare();
            } else {
                return false;
            }
        }

        public boolean failed() {
            return this.failed;
        }
    }

    public record Result(String preview, String send, int width, int height) {
    }
}
