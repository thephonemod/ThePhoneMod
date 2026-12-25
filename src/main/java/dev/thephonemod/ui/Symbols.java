package dev.thephonemod.ui;

import dev.thephonemod.media.Images;
import java.awt.AlphaComposite;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.AffineTransform;
import java.awt.geom.Arc2D;
import java.awt.geom.Area;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Line2D;
import java.awt.geom.Path2D;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.util.HashMap;
import java.util.Map;

final class Symbols {
    private static final Map<String, Images.LiveTexture> made = new HashMap<>();
    private static int next;
    static float ps = 2.0F;

    private Symbols() {
    }

    private interface Pen {
        void draw(Graphics2D g);
    }

    private static Images.LiveTexture sprite(String key, int w, int h, Pen pen) {
        Images.LiveTexture t = made.get(key);
        if (t == null) {
            if (made.size() > 900) {
                made.values().forEach(Images.LiveTexture::clear);
                made.clear();
            }

            BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
            Graphics2D g = img.createGraphics();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
            g.setColor(Color.WHITE);
            pen.draw(g);
            g.dispose();
            int[] px = img.getRGB(0, 0, w, h, null, 0, w);
            if (!key.startsWith("*")) {
                for (int i = 0; i < px.length; i++) {
                    px[i] |= 0xFFFFFF;
                }
            }

            t = new Images.LiveTexture("thephonemod/symbol_" + next++, true, true);
            t.setArgb(px, w, h);
            made.put(key, t);
        }

        return t.prepare() ? t : null;
    }

    static float snap(float v) {
        return Math.round(v * ps) / ps;
    }

    static void icon(Gfx g, String name, float cx, float cy, float size, int color) {
        int n = Math.max(4, Math.round(size * ps));
        Images.LiveTexture t = sprite(name + n, n, n, p -> {
            p.scale(n / 24.0, n / 24.0);
            p.setStroke(new BasicStroke(Math.max(1.9F, 24.0F / n * 1.05F), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            shape(p, name);
        });
        if (t != null && color >>> 24 != 0) {
            float s = n / ps;
            g.stamp(t.id, snap(cx - s / 2.0F), snap(cy - s / 2.0F), s, s, 0, 0, n, n, n, n, color);
        }
    }

    static void rect(Gfx g, float x, float y, float w, float h, int color) {
        float x1 = snap(x);
        float y1 = snap(y);
        int pw = Math.round((snap(x + w) - x1) * ps);
        int ph = Math.round((snap(y + h) - y1) * ps);
        if (pw > 0 && ph > 0 && color >>> 24 != 0) {
            g.push(x1, y1, 1.0F / ps);
            g.fill(0, 0, pw, ph, color);
            g.pop();
        }
    }

    static void round(Gfx g, float x, float y, float w, float h, float r, int color) {
        round(g, x, y, w, h, r, r, color);
    }

    static void round(Gfx g, float x, float y, float w, float h, float top, float bottom, int color) {
        if (w <= 0.0F || h <= 0.0F || color >>> 24 == 0) {
            return;
        }

        float x1 = snap(x);
        float y1 = snap(y);
        float x2 = snap(x + w);
        float y2 = snap(y + h);
        float most = Math.min(x2 - x1, y2 - y1) / 2.0F;
        int a = Math.round(Math.min(top, most) * ps);
        int b = Math.round(Math.min(bottom, most) * ps);
        float ra = a / ps;
        float rb = b / ps;
        rect(g, x1, y1 + ra, x2 - x1, y2 - rb - y1 - ra, color);
        if (a > 0) {
            Images.LiveTexture t = disc(a);
            if (t != null) {
                g.stamp(t.id, x1, y1, ra, ra, 0, 0, a, a, a * 2, a * 2, color);
                g.stamp(t.id, x2 - ra, y1, ra, ra, a, 0, a, a, a * 2, a * 2, color);
            }

            rect(g, x1 + ra, y1, x2 - x1 - ra * 2.0F, ra, color);
        }

        if (b > 0) {
            Images.LiveTexture t = disc(b);
            if (t != null) {
                g.stamp(t.id, x1, y2 - rb, rb, rb, 0, b, b, b, b * 2, b * 2, color);
                g.stamp(t.id, x2 - rb, y2 - rb, rb, rb, b, b, b, b, b * 2, b * 2, color);
            }

            rect(g, x1 + rb, y2 - rb, x2 - x1 - rb * 2.0F, rb, color);
        }
    }

    private static Images.LiveTexture disc(int r) {
        return sprite("disc" + r, r * 2, r * 2, p -> p.fill(new Ellipse2D.Float(0, 0, r * 2, r * 2)));
    }

    static void circle(Gfx g, float cx, float cy, float r, int color) {
        round(g, cx - r, cy - r, r * 2.0F, r * 2.0F, r, color);
    }

    static void corners(Gfx g, float x, float y, float w, float h, float r, int color) {
        int n = Math.max(1, Math.round(r * ps));
        Images.LiveTexture t = sprite("corner" + n, n * 2, n * 2, p -> {
            p.fillRect(0, 0, n * 2, n * 2);
            p.setComposite(AlphaComposite.DstOut);
            p.fill(new Ellipse2D.Float(0, 0, n * 2, n * 2));
        });
        if (t != null) {
            float s = n / ps;
            float x1 = snap(x);
            float y1 = snap(y);
            float x2 = snap(x + w);
            float y2 = snap(y + h);
            g.stamp(t.id, x1, y1, s, s, 0, 0, n, n, n * 2, n * 2, color);
            g.stamp(t.id, x2 - s, y1, s, s, n, 0, n, n, n * 2, n * 2, color);
            g.stamp(t.id, x1, y2 - s, s, s, 0, n, n, n, n * 2, n * 2, color);
            g.stamp(t.id, x2 - s, y2 - s, s, s, n, n, n, n, n * 2, n * 2, color);
        }
    }

    static void shadow(Gfx g, float x, float y, float w, float h, float r, float spread, int strength) {
        int steps = 4;

        for (int i = steps; i >= 1; i--) {
            float s = spread * i / steps;
            round(g, x - s, y - s + spread * 0.25F, w + s * 2.0F, h + s * 2.0F, r + s, strength / (steps * 2) << 24);
        }
    }

    static void ring(Gfx g, float cx, float cy, float r, float width, float part, int color) {
        int n = Math.max(4, Math.round(r * 2.0F * ps));
        int deg = Math.round(Math.max(0.0F, Math.min(1.0F, part)) * 60.0F) * 6;
        float lw = Math.max(1.0F, width * ps);
        Images.LiveTexture t = sprite("ring" + n + "_" + deg + "_" + Math.round(lw * 4.0F), n, n, p -> {
            p.setStroke(new BasicStroke(lw, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            p.draw(new Arc2D.Float(lw / 2.0F, lw / 2.0F, n - lw, n - lw, 90, -deg, Arc2D.OPEN));
        });
        if (t != null) {
            float s = n / ps;
            g.stamp(t.id, snap(cx - s / 2.0F), snap(cy - s / 2.0F), s, s, 0, 0, n, n, n, n, color);
        }
    }

    static void spinner(Gfx g, float cx, float cy, float size, int color) {
        int n = Math.max(6, Math.round(size * ps));
        int at = (int)(System.currentTimeMillis() / 90L % 8L);
        Images.LiveTexture t = sprite("spin" + n + "_" + at, n, n, p -> {
            p.scale(n / 24.0, n / 24.0);
            p.setStroke(new BasicStroke(2.6F, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));

            for (int i = 0; i < 8; i++) {
                double a = Math.PI * 2.0 * i / 8.0;
                p.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC, 0.18F + 0.82F * (((i - at) % 8 + 8) % 8) / 7.0F));
                p.draw(new Line2D.Double(12 + Math.sin(a) * 5.4, 12 - Math.cos(a) * 5.4, 12 + Math.sin(a) * 9.6, 12 - Math.cos(a) * 9.6));
            }
        });
        if (t != null) {
            float s = n / ps;
            g.stamp(t.id, snap(cx - s / 2.0F), snap(cy - s / 2.0F), s, s, 0, 0, n, n, n, n, color);
        }
    }

    private static void line(Graphics2D g, double... p) {
        Path2D.Double d = new Path2D.Double();
        d.moveTo(p[0], p[1]);

        for (int i = 2; i + 1 < p.length; i += 2) {
            d.lineTo(p[i], p[i + 1]);
        }

        g.draw(d);
    }

    private static void box(Graphics2D g, double x, double y, double w, double h, double r) {
        g.draw(new RoundRectangle2D.Double(x, y, w, h, r * 2.0, r * 2.0));
    }

    private static void full(Graphics2D g, double x, double y, double w, double h, double r) {
        g.fill(new RoundRectangle2D.Double(x, y, w, h, r * 2.0, r * 2.0));
    }

    private static void circleLine(Graphics2D g, double x, double y, double r) {
        g.draw(new Ellipse2D.Double(x - r, y - r, r * 2.0, r * 2.0));
    }

    private static void dot(Graphics2D g, double x, double y, double r) {
        g.fill(new Ellipse2D.Double(x - r, y - r, r * 2.0, r * 2.0));
    }

    private static Path2D star(double cx, double cy, double r) {
        Path2D.Double d = new Path2D.Double();

        for (int i = 0; i < 10; i++) {
            double a = Math.PI * i / 5.0;
            double k = i % 2 == 0 ? r : r * 0.42;
            double x = cx + Math.sin(a) * k;
            double y = cy - Math.cos(a) * k;
            if (i == 0) {
                d.moveTo(x, y);
            } else {
                d.lineTo(x, y);
            }
        }

        d.closePath();
        return d;
    }

    private static void speaker(Graphics2D g) {
        Path2D.Double d = new Path2D.Double();
        d.moveTo(3.5, 9.5);
        d.lineTo(6.5, 9.5);
        d.lineTo(11, 5.5);
        d.lineTo(11, 18.5);
        d.lineTo(6.5, 14.5);
        d.lineTo(3.5, 14.5);
        d.closePath();
        g.fill(d);
        g.draw(d);
    }

    private static void microphone(Graphics2D g) {
        full(g, 9, 2.8, 6, 11.5, 3);
        g.draw(new Arc2D.Double(6, 5.2, 12, 12, 180, 180, Arc2D.OPEN));
        line(g, 12, 17.2, 12, 20.6);
        line(g, 8.6, 20.8, 15.4, 20.8);
    }

    private static void shape(Graphics2D g, String name) {
        switch (name) {
            case "back" -> line(g, 15.2, 4.2, 7.8, 12, 15.2, 19.8);
            case "forward" -> line(g, 8.8, 4.2, 16.2, 12, 8.8, 19.8);
            case "up" -> line(g, 4.5, 15.5, 12, 8.5, 19.5, 15.5);
            case "down" -> line(g, 4.5, 8.5, 12, 15.5, 19.5, 8.5);
            case "share" -> {
                line(g, 8.4, 9.2, 5.6, 9.2, 5.6, 21, 18.4, 21, 18.4, 9.2, 15.6, 9.2);
                line(g, 12, 14.8, 12, 2.8);
                line(g, 8.4, 6.2, 12, 2.6, 15.6, 6.2);
            }
            case "external" -> {
                line(g, 11, 6, 5, 6, 5, 19.5, 18.5, 19.5, 18.5, 13.5);
                line(g, 11, 13.5, 20, 4.5);
                line(g, 14.2, 4, 20.4, 4, 20.4, 10.2);
            }
            case "book" -> {
                Path2D.Double d = new Path2D.Double();
                d.moveTo(12, 7);
                d.curveTo(9.6, 5.2, 6, 4.8, 2.8, 5.2);
                d.lineTo(2.8, 18.6);
                d.curveTo(6, 18.2, 9.6, 18.6, 12, 20.4);
                d.curveTo(14.4, 18.6, 18, 18.2, 21.2, 18.6);
                d.lineTo(21.2, 5.2);
                d.curveTo(18, 4.8, 14.4, 5.2, 12, 7);
                d.closePath();
                g.draw(d);
                line(g, 12, 7, 12, 20.2);
            }
            case "tabs" -> {
                box(g, 3, 8, 13, 13, 2.6);
                Path2D.Double d = new Path2D.Double();
                d.moveTo(8, 5.6);
                d.curveTo(8, 4, 9, 3, 10.6, 3);
                d.lineTo(18.4, 3);
                d.curveTo(20, 3, 21, 4, 21, 5.6);
                d.lineTo(21, 13.4);
                d.curveTo(21, 15, 20, 16, 18.4, 16);
                g.draw(d);
            }
            case "copy" -> {
                box(g, 4, 7.5, 11, 13.5, 2);
                line(g, 9, 3.6, 17.4, 3.6, 20, 6.2, 20, 16.6, 18.6, 16.6);
            }
            case "reload" -> {
                g.draw(new Arc2D.Double(4.4, 5.2, 15.2, 15.2, 62, 296, Arc2D.OPEN));
                Path2D.Double d = new Path2D.Double();
                d.moveTo(11.2, 1.6);
                d.lineTo(16.2, 5.6);
                d.lineTo(11.2, 9.2);
                g.draw(d);
            }
            case "x" -> {
                line(g, 5.5, 5.5, 18.5, 18.5);
                line(g, 18.5, 5.5, 5.5, 18.5);
            }
            case "xdisc" -> {
                Area a = new Area(new Ellipse2D.Double(1.5, 1.5, 21, 21));
                BasicStroke s = new BasicStroke(2.2F, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND);
                a.subtract(new Area(s.createStrokedShape(new Line2D.Double(8.2, 8.2, 15.8, 15.8))));
                a.subtract(new Area(s.createStrokedShape(new Line2D.Double(15.8, 8.2, 8.2, 15.8))));
                g.fill(a);
            }
            case "lock" -> {
                full(g, 5, 10.4, 14, 10.8, 2.4);
                g.setStroke(new BasicStroke(2.3F, BasicStroke.CAP_BUTT, BasicStroke.JOIN_ROUND));
                Path2D.Double d = new Path2D.Double();
                d.moveTo(8, 11);
                d.lineTo(8, 7.4);
                d.curveTo(8, 1.6, 16, 1.6, 16, 7.4);
                d.lineTo(16, 11);
                g.draw(d);
            }
            case "menu" -> {
                box(g, 3.6, 4, 16.8, 8.4, 2.2);
                line(g, 3.8, 16.4, 20.2, 16.4);
                line(g, 3.8, 20.2, 14.2, 20.2);
            }
            case "reader" -> {
                line(g, 4, 5.2, 20, 5.2);
                line(g, 4, 9.8, 20, 9.8);
                line(g, 4, 14.4, 20, 14.4);
                line(g, 4, 19, 13, 19);
            }
            case "plus" -> {
                line(g, 12, 4, 12, 20);
                line(g, 4, 12, 20, 12);
            }
            case "minus" -> line(g, 4, 12, 20, 12);
            case "search" -> {
                circleLine(g, 10.2, 10.2, 6.6);
                line(g, 15.2, 15.2, 20.6, 20.6);
            }
            case "find" -> {
                line(g, 17, 9, 17, 3.4, 4, 3.4, 4, 20.6, 9, 20.6);
                line(g, 7.4, 7.6, 13.4, 7.6);
                line(g, 7.4, 11.4, 10, 11.4);
                circleLine(g, 14.4, 15.2, 3.8);
                line(g, 17.4, 18.2, 20.6, 21.4);
            }
            case "star" -> g.draw(star(12, 12.8, 10));
            case "starfull" -> {
                g.fill(star(12, 12.8, 10));
                g.draw(star(12, 12.8, 10));
            }
            case "clock" -> {
                circleLine(g, 12, 12, 9.2);
                line(g, 12, 6.4, 12, 12.4, 16, 14.4);
            }
            case "glasses" -> {
                circleLine(g, 6.4, 14.4, 3.9);
                circleLine(g, 17.6, 14.4, 3.9);
                g.draw(new Arc2D.Double(10, 11.8, 4, 4, 20, 140, Arc2D.OPEN));
                line(g, 2.8, 12.6, 5.2, 6);
                line(g, 21.2, 12.6, 18.8, 6);
            }
            case "bookmark" -> line(g, 6.2, 3.4, 17.8, 3.4, 17.8, 20.8, 12, 15.8, 6.2, 20.8, 6.2, 3.4);
            case "folder" -> line(g, 3, 19.2, 3, 5, 9.4, 5, 11.6, 7.4, 21, 7.4, 21, 19.2, 3, 19.2);
            case "dots" -> {
                dot(g, 5, 12, 2);
                dot(g, 12, 12, 2);
                dot(g, 19, 12, 2);
            }
            case "check" -> line(g, 4.6, 12.8, 9.8, 18.2, 19.4, 6);
            case "globe" -> {
                circleLine(g, 12, 12, 9.2);
                g.draw(new Ellipse2D.Double(7.8, 2.8, 8.4, 18.4));
                line(g, 3, 12, 21, 12);
            }
            case "speaker" -> {
                speaker(g);
                g.draw(new Arc2D.Double(9, 8, 8, 8, -42, 84, Arc2D.OPEN));
                g.draw(new Arc2D.Double(6.4, 4.4, 15.2, 15.2, -42, 84, Arc2D.OPEN));
            }
            case "muted" -> {
                speaker(g);
                line(g, 14.6, 9.2, 20.2, 14.8);
                line(g, 20.2, 9.2, 14.6, 14.8);
            }
            case "mic" -> microphone(g);
            case "micoff" -> {
                microphone(g);
                g.setComposite(AlphaComposite.DstOut);
                g.setStroke(new BasicStroke(5.0F));
                line(g, 4, 3, 20, 21);
                g.setComposite(AlphaComposite.SrcOver);
                g.setStroke(new BasicStroke(1.9F, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                line(g, 4, 3, 20, 21);
            }
            case "trash" -> {
                line(g, 4, 6.4, 20, 6.4);
                line(g, 9, 6, 9, 3.4, 15, 3.4, 15, 6);
                line(g, 5.8, 6.6, 6.8, 21, 17.2, 21, 18.2, 6.6);
                line(g, 10, 10.4, 10.2, 17);
                line(g, 14, 10.4, 13.8, 17);
            }
            case "download" -> {
                circleLine(g, 12, 12, 9.4);
                line(g, 12, 6.8, 12, 16.6);
                line(g, 8, 12.8, 12, 16.8, 16, 12.8);
            }
            case "computer" -> {
                box(g, 2.6, 4, 18.8, 12.6, 2);
                line(g, 12, 16.8, 12, 20.4);
                line(g, 7.6, 20.6, 16.4, 20.6);
            }
            case "phone" -> {
                box(g, 6.6, 2.4, 10.8, 19.2, 2.6);
                line(g, 10.6, 18.6, 13.4, 18.6);
            }
            case "hand" -> {
                g.setStroke(new BasicStroke(2.9F, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                line(g, 8, 13, 8, 6);
                line(g, 11.4, 12, 11.4, 3.8);
                line(g, 14.8, 12, 14.8, 4.8);
                line(g, 18.1, 14, 18.1, 7.8);
                line(g, 4, 13.2, 8, 18);
                full(g, 6.6, 11, 12.9, 10.6, 5);
            }
            case "photo" -> {
                box(g, 2.8, 4.4, 18.4, 15.2, 2.4);
                dot(g, 8, 9.4, 1.7);
                line(g, 3.4, 17.6, 9.2, 12.8, 12.6, 16, 16.4, 11.4, 20.8, 16);
            }
            case "link" -> {
                AffineTransform was = g.getTransform();
                g.rotate(-Math.PI / 4.0, 12, 12);
                g.draw(new Arc2D.Double(1.6, 8.6, 6.8, 6.8, 90, 180, Arc2D.OPEN));
                line(g, 5, 8.6, 9.4, 8.6);
                line(g, 5, 15.4, 9.4, 15.4);
                g.draw(new Arc2D.Double(15.6, 8.6, 6.8, 6.8, -90, 180, Arc2D.OPEN));
                line(g, 19, 8.6, 14.6, 8.6);
                line(g, 19, 15.4, 14.6, 15.4);
                line(g, 8, 12, 16, 12);
                g.setTransform(was);
            }
            case "message" -> {
                Path2D.Double d = new Path2D.Double();
                d.moveTo(12, 3.6);
                d.curveTo(24.4, 3.6, 24.4, 18.2, 12, 18.2);
                d.curveTo(10.8, 18.2, 9.8, 18.1, 8.8, 17.8);
                d.curveTo(7.6, 19.2, 6, 20.2, 4, 20.4);
                d.curveTo(4.8, 19.2, 5.2, 17.8, 5, 16.2);
                d.curveTo(0.4, 11.4, 3.6, 3.6, 12, 3.6);
                d.closePath();
                g.draw(d);
            }
            case "expand" -> {
                line(g, 13.6, 10.4, 20.4, 3.6);
                line(g, 14.4, 3.4, 20.6, 3.4, 20.6, 9.6);
                line(g, 10.4, 13.6, 3.6, 20.4);
                line(g, 3.4, 14.4, 3.4, 20.6, 9.6, 20.6);
            }
            case "shrink" -> {
                line(g, 14, 10, 20.6, 3.4);
                line(g, 13.8, 4, 13.8, 10.2, 20, 10.2);
                line(g, 10, 14, 3.4, 20.6);
                line(g, 4, 13.8, 10.2, 13.8, 10.2, 20);
            }
            case "gear" -> {
                Area a = new Area(new Ellipse2D.Double(4.6, 4.6, 14.8, 14.8));

                for (int i = 0; i < 8; i++) {
                    Area t = new Area(new RoundRectangle2D.Double(10.3, 1.8, 3.4, 6, 1.6, 1.6));
                    t.transform(AffineTransform.getRotateInstance(Math.PI * i / 4.0, 12, 12));
                    a.add(t);
                }

                a.subtract(new Area(new Ellipse2D.Double(8.2, 8.2, 7.6, 7.6)));
                g.fill(a);
            }
            case "fillup" -> {
                line(g, 6, 14.6, 6, 6, 14.6, 6);
                line(g, 6.4, 6.4, 18, 18);
            }
            case "warning" -> {
                line(g, 12, 3.4, 22, 20.4, 2, 20.4, 12, 3.4);
                line(g, 12, 9.4, 12, 14.2);
                dot(g, 12, 17.2, 1.2);
            }
            case "pencil" -> {
                line(g, 4, 20, 5.2, 15.4, 16.6, 4, 20, 7.4, 8.6, 18.8, 4, 20);
                line(g, 14, 6.6, 17.4, 10);
            }
            case "offline" -> {
                g.draw(new Arc2D.Double(2, 5.4, 20, 20, 48, 84, Arc2D.OPEN));
                g.draw(new Arc2D.Double(6, 9.6, 12, 12, 48, 84, Arc2D.OPEN));
                dot(g, 12, 18, 1.7);
                line(g, 4, 3.4, 20, 20.6);
            }
            default -> circleLine(g, 12, 12, 8);
        }
    }

    static void compass(Gfx g, float cx, float cy, float size, int alpha) {
        int n = Math.max(8, Math.round(size * ps));
        Images.LiveTexture t = sprite("*compass" + n, n, n, p -> {
            p.scale(n / 100.0, n / 100.0);
            p.setPaint(new GradientPaint(50, 0, new Color(0x1FD0FC), 50, 100, new Color(0x1B62EE)));
            p.fill(new Ellipse2D.Double(1, 1, 98, 98));
            p.setColor(Color.WHITE);

            for (int i = 0; i < 48; i++) {
                double a = Math.PI * 2.0 * i / 48.0;
                double in = i % 2 == 0 ? 38 : 41.5;
                p.setStroke(new BasicStroke(1.5F, BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER));
                p.draw(new Line2D.Double(50 + Math.sin(a) * in, 50 - Math.cos(a) * in, 50 + Math.sin(a) * 45.5, 50 - Math.cos(a) * 45.5));
            }

            Path2D.Double red = new Path2D.Double();
            red.moveTo(80, 20);
            red.lineTo(55.6, 55.6);
            red.lineTo(44.4, 44.4);
            red.closePath();
            Path2D.Double white = new Path2D.Double();
            white.moveTo(20, 80);
            white.lineTo(44.4, 44.4);
            white.lineTo(55.6, 55.6);
            white.closePath();
            p.setColor(new Color(0xFF3B30));
            p.fill(red);
            p.setColor(Color.WHITE);
            p.fill(white);
            p.setColor(new Color(0, 0, 0, 34));
            Path2D.Double shade = new Path2D.Double();
            shade.moveTo(80, 20);
            shade.lineTo(55.6, 55.6);
            shade.lineTo(50, 50);
            shade.closePath();
            p.fill(shade);
            Path2D.Double shade2 = new Path2D.Double();
            shade2.moveTo(20, 80);
            shade2.lineTo(55.6, 55.6);
            shade2.lineTo(50, 50);
            shade2.closePath();
            p.fill(shade2);
        });
        if (t != null && alpha > 0) {
            float s = n / ps;
            g.stamp(t.id, cx - s / 2.0F, cy - s / 2.0F, s, s, 0, 0, n, n, n, n, alpha << 24 | 0xFFFFFF);
        }
    }
}
