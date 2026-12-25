package dev.thephonemod.games;

import dev.thephonemod.compat.BlockArt.Tex;
import dev.thephonemod.games.CaseDesign.Shape;
import dev.thephonemod.games.CaseDesign.Sticker;

public final class PhoneArt {
    public static final int K = 4;
    public static final int M = 8;
    public static final int W = CaseDesign.W * K + 2 * M;
    public static final int H = CaseDesign.H * K + 2 * M;

    private PhoneArt() {
    }

    private static int thick(CaseDesign c) {
        return Math.max(1, Math.round(PhoneMesh.side(c.shape()) / PhoneMesh.P * K));
    }

    private static int zone(CaseDesign c, int px, int py) {
        int bw = CaseDesign.W * K;
        int bh = CaseDesign.H * K;
        int x = px - M;
        int y = py - M;
        boolean in = x >= 0 && y >= 0 && x < bw && y < bh;
        boolean notch = in && (x < K || x >= bw - K) && (y < K || y >= bh - K);
        if (in && !notch) {
            return 2;
        }

        if (c == null) {
            return 0;
        }

        if (in) {
            return 1;
        }

        int t = thick(c);
        int ox = x < 0 ? -x : x - bw + 1;
        int oy = y < 0 ? -y : y - bh + 1;
        boolean both = ox > 0 && oy > 0;
        if (ox <= t && oy <= t) {
            return !both || c.shape() == Shape.RUGGED || c.shape() == Shape.BRICK ? 1 : 0;
        }

        if (c.shape() == Shape.RUGGED && ox <= t + 1 && oy <= t + 1 && !both) {
            int dx = Math.min(x, bw - 1 - x);
            int dy = Math.min(y, bh - 1 - y);
            return Math.max(dx, dy) < 3 * K ? 1 : 0;
        }

        return 0;
    }

    public static int back(String finish, CaseDesign c, int px, int py, long ms) {
        int z = zone(c, px, py);
        if (z == 0) {
            return 0;
        }

        float fx = (px - M + 0.5F) / K;
        float fy = (py - M + 0.5F) / K;
        int cam = camera(finish, c, fx, fy, ms);
        if (cam != 0) {
            return cam;
        }

        int i = (int)Math.floor(fx);
        int j = (int)Math.floor(fy);
        if (c != null && z == 2) {
            for (int k = c.stickers().size() - 1; k >= 0; k--) {
                Sticker s = c.stickers().get(k);
                Tex t = CaseDesign.Stickers.art(s.art());
                float size = PhoneMesh.stickerSize(s.size()) / Math.max(t.w(), t.h());
                int sx = (int)Math.floor((fx - s.x() / 2.0F) / size + t.w() / 2.0F);
                int sy = (int)Math.floor((fy - s.y() / 2.0F) / size + t.h() / 2.0F);
                if (sx >= 0 && sy >= 0 && sx < t.w() && sy < t.h()) {
                    int col = t.at(sx, sy, ms);
                    if (col >>> 24 >= 128) {
                        return 0xFF000000 | col;
                    }
                }
            }
        }

        int body = PhoneMesh.finish(finish, i, j, ms);
        int col;
        if (c == null || z == 2 && c.shape() == Shape.BUMPER) {
            col = body;
        } else {
            boolean beam = z == 1 || c.shape() == Shape.CRATE && PhoneMesh.crateBeam(i, j);
            col = PhoneMesh.over(body, beam && !c.trim().isEmpty() ? c.trimColor(i, j, ms) : c.color(i, j, ms));
            if (z == 1) {
                boolean low = zone(c, px + 1, py) == 0 || zone(c, px, py + 1) == 0;
                boolean high = zone(c, px - 1, py) == 0 || zone(c, px, py - 1) == 0;
                col = low ? Cosmetics.shade(col, 0.68F) : high ? Cosmetics.mixColor(col, -1, 0.22F) : Cosmetics.shade(col, 0.88F);
            } else if (c.shape() == Shape.RIDGED && Math.floorMod(j, 3) == 1) {
                col = Math.floorMod(py - M, K) == K - 1 ? Cosmetics.shade(col, 0.7F) : Cosmetics.mixColor(col, -1, 0.12F);
            } else if (c.shape() == Shape.CRATE && !beam && PhoneMesh.crateBeam(i, j - 1) && Math.floorMod(py - M, K) == 0) {
                col = Cosmetics.shade(col, 0.6F);
            } else if (c.shape() == Shape.CRATE && beam) {
                col = Cosmetics.mixColor(col, -1, 0.08F);
            }
        }

        if (c == null) {
            boolean low = zone(null, px + 1, py) == 0 || zone(null, px, py + 1) == 0;
            col = low ? Cosmetics.shade(col, 0.7F) : col;
        }

        return 0xFF000000 | col;
    }

    private static boolean in(float[] r, float inset, float x, float y) {
        return x >= r[0] + inset && y >= r[1] + inset && x < r[0] + r[2] - inset && y < r[1] + r[3] - inset;
    }

    private static int camera(String finish, CaseDesign c, float x, float y, long ms) {
        if (!in(PhoneMesh.PLATE, 0.0F, x, y)) {
            return 0;
        }

        for (float[] l : PhoneMesh.LENSES) {
            if (in(l, 0.0F, x, y)) {
                return !in(l, 0.5F, x, y) ? PhoneMesh.LENS_RING : x < l[0] + 1.0F && y < l[1] + 1.0F ? PhoneMesh.LENS_GLINT : PhoneMesh.LENS_GLASS;
            }
        }

        if (in(PhoneMesh.FLASH, 0.0F, x, y)) {
            return PhoneMesh.FLASH_COLOR;
        }

        int col = PhoneMesh.plate(finish, c, ms);
        return in(PhoneMesh.PLATE, 0.25F, x, y) ? col : Cosmetics.shade(col, 0.75F);
    }

    public static int front(String finish, CaseDesign c, int px, int py, long ms) {
        int z = zone(c, px, py);
        if (z == 0) {
            return 0;
        }

        int x = px - M;
        int y = py - M;
        if (x >= K && y >= K && x < (CaseDesign.W - 1) * K && y < (CaseDesign.H - 1) * K) {
            return 0;
        }

        int i = Math.floorDiv(x, K);
        int j = Math.floorDiv(y, K);
        int col = PhoneMesh.finish(finish, i, j, ms);
        if (z == 1) {
            col = PhoneMesh.over(col, c.trim().isEmpty() ? c.color(CaseDesign.W - 1 - i, j, ms) : c.trimColor(i, j, ms));
        }

        boolean low = zone(c, px + 1, py) == 0 || zone(c, px, py + 1) == 0;
        boolean high = zone(c, px - 1, py) == 0 || zone(c, px, py - 1) == 0;
        return 0xFF000000 | (low ? Cosmetics.shade(col, 0.65F) : high ? Cosmetics.mixColor(col, -1, 0.25F) : col);
    }

    public static boolean moving(CaseDesign c) {
        return c != null && c.animated();
    }
}
