package dev.thephonemod.media;

import dev.thephonemod.ThePhoneMod;
import dev.thephonemod.video.Clip;
import dev.thephonemod.video.FrameStore;
import java.awt.AlphaComposite;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.Arrays;
import java.util.Iterator;
import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.metadata.IIOMetadata;
import javax.imageio.stream.ImageInputStream;
import org.w3c.dom.Node;

public final class Drops {
    public static final int MAX_FILES = 4;
    public static final long MAX_IMAGE_BYTES = 26214400L;
    public static final long MAX_GIF_BYTES = 20971520L;
    public static final long MAX_VIDEO_BYTES = 209715200L;
    private static final int MAX_GIF_FRAMES = 600;

    private Drops() {
    }

    public static Kind sniff(byte[] head) {
        if (head.length >= 8 && (head[0] & 255) == 137 && head[1] == 80 && head[2] == 78 && head[3] == 71 && head[4] == 13 && head[5] == 10) {
            return Kind.IMAGE;
        }

        if (head.length >= 3 && (head[0] & 255) == 255 && (head[1] & 255) == 216 && (head[2] & 255) == 255) {
            return Kind.IMAGE;
        }

        if (head.length >= 6 && head[0] == 71 && head[1] == 73 && head[2] == 70 && head[3] == 56 && (head[4] == 55 || head[4] == 57) && head[5] == 97) {
            return Kind.GIF;
        }

        if (head.length >= 12 && head[4] == 102 && head[5] == 116 && head[6] == 121 && head[7] == 112) {
            String brand = new String(head, 8, 4, StandardCharsets.US_ASCII);
            if (brand.startsWith("mp4")
                || brand.startsWith("iso")
                || brand.startsWith("avc")
                || brand.equals("M4V ")
                || brand.equals("qt  ")
                || brand.startsWith("3gp")
                || brand.equals("MSNV")
                || brand.startsWith("dash")) {
                return Kind.VIDEO;
            }
        }

        return Kind.UNKNOWN;
    }

    public static Result read(Path file) {
        String name = file.getFileName() == null ? "file" : file.getFileName().toString();

        try {
            BasicFileAttributes at = Files.readAttributes(file, BasicFileAttributes.class, LinkOption.NOFOLLOW_LINKS);
            if (at.isSymbolicLink() || at.isOther()) {
                return new Refused(name, "links and shortcuts can't be dropped");
            }

            if (at.isDirectory()) {
                return new Refused(name, "folders can't be dropped");
            }

            if (at.isRegularFile() && at.size() != 0L) {
                byte[] head = new byte[16];

                int n;
                try (InputStream in = Files.newInputStream(file, LinkOption.NOFOLLOW_LINKS)) {
                    n = in.readNBytes(head, 0, head.length);
                }

                Kind kind = sniff(Arrays.copyOf(head, n));
                long size = at.size();
                switch (kind) {
                    case IMAGE:
                        if (size > 26214400L) {
                            return new Refused(name, "pictures can be up to 25 MB");
                        }

                        BufferedImage img = Images.read(file);
                        return new Still(img, (head[0] & 255) == 137, name);
                    case GIF:
                        if (size > 20971520L) {
                            return new Refused(name, "GIFs can be up to 20 MB");
                        }

                        return readGif(file, name);
                    case VIDEO:
                        if (size > 209715200L) {
                            return new Refused(name, "videos can be up to 200 MB");
                        }

                        return new Moving(Clip.fromFile(file), name);
                    default:
                        return new Refused(name, "only pictures (PNG, JPEG), GIFs and MP4 videos can be dropped");
                }
            } else {
                return new Refused(name, "that isn't a file");
            }
        } catch (Throwable e) {
            ThePhoneMod.LOG.info("The Phone Mod: couldn't read dropped file {}: {}", name, e.toString());
            return new Refused(name, "couldn't read it");
        }
    }

    static Result readGif(Path file, String name) throws IOException {
        try (ImageInputStream in = ImageIO.createImageInputStream(file.toFile())) {
            if (in == null) {
                throw new IOException("unreadable");
            }

            Iterator<ImageReader> it = ImageIO.getImageReadersByFormatName("gif");
            if (!it.hasNext()) {
                throw new IOException("no GIF reader");
            }

            ImageReader r = it.next();

            try {
                r.setInput(in, false, false);
                int w = -1;
                int h = -1;
                IIOMetadata sm = r.getStreamMetadata();
                if (sm != null) {
                    Node lsd = child(sm.getAsTree("javax_imageio_gif_stream_1.0"), "LogicalScreenDescriptor");
                    if (lsd != null) {
                        w = intAttr(lsd, "logicalScreenWidth");
                        h = intAttr(lsd, "logicalScreenHeight");
                    }
                }

                if (w <= 0 || h <= 0) {
                    w = r.getWidth(0);
                    h = r.getHeight(0);
                }

                if (w > 0 && h > 0 && w <= 2048 && h <= 2048) {
                    BufferedImage canvas = new BufferedImage(w, h, 2);
                    Clip.Spec spec = Clip.offered();
                    FrameStore frames = new FrameStore(spec.w(), spec.h());
                    BufferedImage first = null;
                    double t = 0.0;
                    double nextT = 0.0;
                    int count = 0;

                    for (int i = 0; i < 600 && frames.size() < spec.maxFrames(); i++) {
                        IIOMetadata md;
                        BufferedImage f;
                        try {
                            f = r.read(i);
                            md = r.getImageMetadata(i);
                        } catch (IndexOutOfBoundsException end) {
                            break;
                        }

                        if (f.getWidth() > 2048 || f.getHeight() > 2048) {
                            throw new IOException("GIF frame too big");
                        }

                        Node root = md.getAsTree("javax_imageio_gif_image_1.0");
                        Node desc = child(root, "ImageDescriptor");
                        Node gce = child(root, "GraphicControlExtension");
                        int x = desc == null ? 0 : intAttr(desc, "imageLeftPosition");
                        int y = desc == null ? 0 : intAttr(desc, "imageTopPosition");
                        int delay = gce == null ? 10 : intAttr(gce, "delayTime");
                        String disposal = gce == null ? "none" : gce.getAttributes().getNamedItem("disposalMethod").getNodeValue();
                        BufferedImage before = "restoreToPrevious".equals(disposal) ? copy(canvas) : null;
                        Graphics2D g = canvas.createGraphics();
                        g.drawImage(f, x, y, null);
                        g.dispose();
                        BufferedImage shown = copy(canvas);
                        if (first == null) {
                            first = shown;
                        }

                        count++;
                        double dur = (delay < 2 ? 10 : delay) / 100.0;
                        int[] px = Clip.fit(shown, spec.w(), spec.h());
                        boolean firstCopy = true;

                        while (nextT < t + dur && frames.size() < spec.maxFrames()) {
                            if (firstCopy) {
                                frames.add(px);
                            } else {
                                frames.repeatLast();
                            }

                            firstCopy = false;
                            nextT += 1.0 / spec.fps();
                        }

                        t += dur;
                        if ("restoreToBackgroundColor".equals(disposal)) {
                            Graphics2D c = canvas.createGraphics();
                            c.setComposite(AlphaComposite.Clear);
                            c.fillRect(x, y, f.getWidth(), f.getHeight());
                            c.dispose();
                        } else if (before != null) {
                            canvas = before;
                        }
                    }

                    if (first == null) {
                        throw new IOException("no frames");
                    }

                    if (count == 1) {
                        return new Still(first, true, name);
                    }

                    int loop = frames.size();

                    while (frames.size() < spec.fps() * 3 && loop > 0) {
                        frames.repeat(frames.size() % loop);
                    }

                    return new Moving(new Clip(frames, spec.w(), spec.h(), spec.fps()), name);
                } else {
                    throw new IOException("GIF too big (" + w + "x" + h + ")");
                }
            } finally {
                r.dispose();
            }
        } catch (RuntimeException e) {
            throw new IOException("unreadable GIF", e);
        }
    }

    private static BufferedImage copy(BufferedImage src) {
        BufferedImage b = new BufferedImage(src.getWidth(), src.getHeight(), 2);
        Graphics2D g = b.createGraphics();
        g.drawImage(src, 0, 0, null);
        g.dispose();
        return b;
    }

    private static Node child(Node n, String name) {
        if (n == null) {
            return null;
        }

        for (Node c = n.getFirstChild(); c != null; c = c.getNextSibling()) {
            if (name.equals(c.getNodeName())) {
                return c;
            }
        }

        return null;
    }

    private static int intAttr(Node n, String attr) {
        Node a = n.getAttributes() == null ? null : n.getAttributes().getNamedItem(attr);

        try {
            return a == null ? 0 : Integer.parseInt(a.getNodeValue());
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    public enum Kind {
        IMAGE,
        GIF,
        VIDEO,
        UNKNOWN;
    }

    public record Moving(Clip clip, String name) implements Result {
    }

    public record Refused(String name, String why) implements Result {
    }

    public sealed interface Result permits Still, Moving, Refused {
    }

    public record Still(BufferedImage image, boolean png, String name) implements Result {
    }
}
