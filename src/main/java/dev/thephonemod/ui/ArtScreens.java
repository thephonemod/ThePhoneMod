package dev.thephonemod.ui;

import dev.thephonemod.HandPhone;
import dev.thephonemod.ThePhoneMod;
import dev.thephonemod.media.Images;
import dev.thephonemod.media.Photos;
import dev.thephonemod.tools.PixelArt;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.nio.file.Files;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import javax.imageio.ImageIO;
import net.minecraft.client.Minecraft;

abstract class ArtScreens extends SocialScreens {
    static final int PIXEL_COLOR = 0xFFFF6F61;
    static final int[] PIXEL_PALETTE = new int[]{
        0xFF000000,
        0xFF3A3A42,
        0xFF8E8E93,
        -1,
        0xFF7A1F1F,
        0xFFE53935,
        0xFFFF8A80,
        0xFFFFB74D,
        0xFFFF9800,
        -5317,
        0xFF8BC34A,
        0xFF2E7D32,
        0xFF00BFA5,
        0xFF29B6F6,
        0xFF1E5FD8,
        0xFF283593,
        0xFF7E57C2,
        0xFFEC407A,
        0xFFFFC0CB,
        0xFF8D6E63,
        0xFF5D4037,
        -8014,
        0xFFC6A57A,
        0xFF4CAF50
    };
    private static final int[] ZOOMS = new int[]{1, 2, 3, 4, 6, 8, 12, 16, 24, 32};
    private static final float MAX_CELL = 40.0F;
    private static final int[] OPACITIES = new int[]{255, 191, 128, 64};
    private static final int BTN = 0xFF2A2A32;
    private static final int BTN_ON = 0xFF3A3A6A;
    private static final int BTN_RED = 0xFF3A2328;
    PixelArt art;
    Tool pixelTool = Tool.PEN;
    int pixelColor = 0xFF000000;
    int pixelBrush = 1;
    boolean pixelOnion = true;
    boolean pixelPlaying;
    boolean pixelFull;
    boolean pixelGrid = true;
    boolean pixelLayers;
    private int pixelZoom;
    private float viewCX = Float.NaN;
    private float viewCY = Float.NaN;
    private int viewX;
    private int viewY;
    private int viewS;
    private int canvasX;
    private int canvasY;
    private int canvasW;
    private float canvasCell = 1.0F;
    private Drag drag = Drag.NONE;
    private int lastCellX = -1;
    private int lastCellY = -1;
    private int selAnchorX;
    private int selAnchorY;
    private boolean selDragged;
    private float panLastX;
    private float panLastY;
    private boolean otherPan;
    private final Images.LiveTexture canvasTex = new Images.LiveTexture("pixel/canvas", false);
    private int canvasFor = -1;
    private int canvasFrameFor = -1;
    private boolean canvasOnionFor;
    private boolean canvasPlayFor;
    int pixelBackground = 0xFF101018;

    public void reloadArt() {
        this.art = null;
        this.canvasFor = -1;
    }

    PixelArt art() {
        if (this.art == null) {
            this.art = PixelArt.load();
        }

        return this.art;
    }

    @Override
    boolean flatOverlay() {
        return this.pixelFull && this.app == PhoneUiBase.App.PIXEL || super.flatOverlay();
    }

    @Override
    void drawFlatOverlay(Gfx g) {
        if (this.pixelFull && this.app == PhoneUiBase.App.PIXEL) {
            this.sx = 0;
            this.sy = 0;
            this.sw = g.width();
            this.sh = g.height();
            g.fill(0, 0, this.sw, this.sh, -233828332);
            this.drawPixelEditor(g, 8, 8, this.sw - 16, this.sh - 16, true);
            this.drawToast(g);
        } else {
            super.drawFlatOverlay(g);
        }
    }

    void drawPixel(Gfx g) {
        int top = this.header(g, "Pixel", true, 58);
        this.iconButton(g, Icons.MINUS, this.sx + this.sw - 51, this.sy + 22, 8, -1, () -> this.zoomBy(-1));
        this.iconButton(g, Icons.PLUS, this.sx + this.sw - 37, this.sy + 22, 8, -1, () -> this.zoomBy(1));
        this.iconButton(g, Icons.EXPAND, this.sx + this.sw - 24, this.sy + 22, 9, -1, () -> this.pixelFull = true);
        this.iconButton(g, Icons.SEND, this.sx + this.sw - 10, this.sy + 22, 9, 0xFFFF6F61, () -> this.go(PhoneUiBase.App.PIXEL_POST));
        this.drawPixelEditor(g, this.sx + 4, top + 3, this.sw - 8, this.sy + this.sh - 10 - top - 3, false);
    }

    void pixelDrag() {
        if (this.drag != Drag.NONE && this.app == PhoneUiBase.App.PIXEL && !this.pixelPlaying) {
            float[] c = this.pixelCursor();
            if (c != null && this.canvasW > 0) {
                PixelArt a = this.art();
                int x = this.cellX(c[0]);
                int y = this.cellY(c[1]);
                switch (this.drag) {
                    case PAINT:
                        this.paintAt(x, y, false);
                        break;
                    case SELECT:
                        if (x != this.selAnchorX || y != this.selAnchorY || this.selDragged) {
                            this.selDragged = true;
                            a.select(this.selAnchorX, this.selAnchorY, x, y);
                        }
                        break;
                    case MOVE:
                        if (x != this.lastCellX || y != this.lastCellY) {
                            a.moveSelection(x - this.lastCellX, y - this.lastCellY);
                        }

                        this.lastCellX = x;
                        this.lastCellY = y;
                        break;
                    case PAN:
                        this.pan(c[0] - this.panLastX, c[1] - this.panLastY);
                        this.panLastX = c[0];
                        this.panLastY = c[1];
                }
            }
        }
    }

    void pixelRelease() {
        if (this.drag != Drag.NONE) {
            this.pixelDrag();
            Drag was = this.drag;
            this.drag = Drag.NONE;
            this.lastCellX = this.lastCellY = -1;
            if (was == Drag.SELECT && !this.selDragged) {
                this.art().clearSelection();
            }

            if (was != Drag.PAN) {
                this.art().save();
            }
        }
    }

    boolean pixelPanDrag(double mx, double my) {
        if (this.otherPan && this.app == PhoneUiBase.App.PIXEL) {
            float[] p = this.toEditor(mx, my);
            if (p != null) {
                this.pan(p[0] - this.panLastX, p[1] - this.panLastY);
                this.panLastX = p[0];
                this.panLastY = p[1];
            }

            return true;
        } else {
            return false;
        }
    }

    void pixelPanEnd() {
        this.otherPan = false;
    }

    boolean pixelWheel(double amount) {
        if (this.app == PhoneUiBase.App.PIXEL && this.popup == null && amount != 0.0) {
            float[] c = this.pixelCursor();
            if (c != null && c[0] >= this.viewX && c[0] < this.viewX + this.viewS && c[1] >= this.viewY && c[1] < this.viewY + this.viewS) {
                this.zoomAt(amount > 0.0 ? 1 : -1, c[0], c[1]);
            } else {
                this.zoomBy(amount > 0.0 ? 1 : -1);
            }

            return true;
        } else {
            return false;
        }
    }

    boolean pixelEscape() {
        if (this.app != PhoneUiBase.App.PIXEL) {
            return false;
        } else if (this.pixelLayers) {
            this.pixelLayers = false;
            return true;
        } else if (this.art != null && this.art.sel != null) {
            this.art.clearSelection();
            this.art.save();
            return true;
        } else {
            return false;
        }
    }

    private float[] pixelCursor() {
        return this.lastMouseX < 0 ? null : this.toEditor(this.lastMouseX, this.lastMouseY);
    }

    private float[] toEditor(double mx, double my) {
        return !this.pixelFull && HandPhone.handMode() ? HandPhone.toPhone(mx, my) : new float[]{(float)mx, (float)my};
    }

    private int cellX(double px) {
        return (int)Math.floor((px - this.canvasX) * this.art().size / this.canvasW);
    }

    private int cellY(double py) {
        return (int)Math.floor((py - this.canvasY) * this.art().size / this.canvasW);
    }

    private void pressCanvas(double px, double py) {
        PixelArt a = this.art();
        int x = this.cellX(px);
        int y = this.cellY(py);
        switch (this.pixelTool) {
            case SELECT:
                if (a.sel != null && a.sel.contains(x, y)) {
                    this.drag = Drag.MOVE;
                    this.lastCellX = x;
                    this.lastCellY = y;
                } else {
                    this.drag = Drag.SELECT;
                    this.selAnchorX = Math.max(0, Math.min(a.size - 1, x));
                    this.selAnchorY = Math.max(0, Math.min(a.size - 1, y));
                    this.selDragged = false;
                }
                break;
            case HAND:
                this.drag = Drag.PAN;
                this.panLastX = (float)px;
                this.panLastY = (float)py;
                break;
            default:
                this.paintAt(x, y, true);
        }
    }

    private float fitCell(int canvasMax, int n) {
        float fit = (float)canvasMax / n;
        return fit >= 1.0F ? (float)Math.floor(fit) : fit;
    }

    private int maxZoom() {
        float fit = this.viewS > 0 ? (float)this.viewS / this.art().size : 1.0F;
        int z = 0;

        while (z + 1 < ZOOMS.length && fit * ZOOMS[z + 1] <= 40.0F) {
            z++;
        }

        return z;
    }

    void zoomBy(int dir) {
        this.zoomAt(dir, this.viewX + this.viewS / 2.0F, this.viewY + this.viewS / 2.0F);
    }

    private void zoomAt(int dir, float px, float py) {
        int to = Math.max(0, Math.min(this.maxZoom(), this.pixelZoom + dir));
        if (to != this.pixelZoom && this.canvasW > 0) {
            float cellOld = this.canvasCell;
            float cellNew = cellOld * ZOOMS[to] / ZOOMS[this.pixelZoom];
            float cx = (px - this.canvasX) / cellOld;
            float cy = (py - this.canvasY) / cellOld;
            this.viewCX = (this.viewX + this.viewS / 2.0F - px) / cellNew + cx;
            this.viewCY = (this.viewY + this.viewS / 2.0F - py) / cellNew + cy;
            this.pixelZoom = to;
            this.layoutCanvas(this.art().size);
        }
    }

    private void pan(float dx, float dy) {
        if (!(this.canvasCell <= 0.0F) && (dx != 0.0F || dy != 0.0F)) {
            this.viewCX = this.viewCX - dx / this.canvasCell;
            this.viewCY = this.viewCY - dy / this.canvasCell;
            this.layoutCanvas(this.art().size);
        }
    }

    private void layoutCanvas(int n) {
        float cell = this.canvasCell;
        float half = this.viewS / 2.0F / cell;
        if (!Float.isNaN(this.viewCX) && !(n * cell <= this.viewS)) {
            this.viewCX = Math.max(half, Math.min(n - half, this.viewCX));
        } else {
            this.viewCX = n / 2.0F;
        }

        if (!Float.isNaN(this.viewCY) && !(n * cell <= this.viewS)) {
            this.viewCY = Math.max(half, Math.min(n - half, this.viewCY));
        } else {
            this.viewCY = n / 2.0F;
        }

        this.canvasW = Math.max(1, Math.round(n * cell));
        this.canvasX = Math.round(this.viewX + this.viewS / 2.0F - this.viewCX * cell);
        this.canvasY = Math.round(this.viewY + this.viewS / 2.0F - this.viewCY * cell);
    }

    private void drawPixelEditor(Gfx g, int x, int y, int w, int h, boolean full) {
        PixelArt a = this.art();
        long now = System.currentTimeMillis();
        if (this.drag != Drag.NONE) {
            if (!this.leftHeld) {
                this.pixelRelease();
            } else {
                this.pixelDrag();
            }
        }

        this.hitButton(x, y, x + w, y + h, 0, () -> {
            if (a.sel != null && this.pixelTool == Tool.SELECT) {
                a.clearSelection();
                a.save();
            }
        });
        boolean wide = w > h * 1.15F;
        int panelW = wide ? Math.min(150, w / 3) : w;
        int canvasMax = Math.max(8, wide ? Math.min(h, w - panelW - 8) : Math.min(w, h - 92));
        float fit = this.fitCell(canvasMax, a.size);
        int cs = Math.max(1, Math.round(fit * a.size));
        int cx = wide ? x + (w - panelW - 8 - cs) / 2 : x + (w - cs) / 2;
        int cy = wide ? y + (h - cs) / 2 : y;
        this.viewX = cx;
        this.viewY = cy;
        this.viewS = cs;
        this.pixelZoom = Math.min(this.pixelZoom, this.maxZoom());
        this.canvasCell = fit * ZOOMS[this.pixelZoom];
        this.layoutCanvas(a.size);
        int shown = this.pixelPlaying ? a.playing(now) : a.frame;
        this.updateCanvas(a, shown);
        this.drawCanvas(g, a, now);
        this.hitButton(cx, cy, cx + cs, cy + cs, 0, () -> {
            if (this.pixelPlaying) {
                this.pixelPlaying = false;
            } else if (!this.pixelLayers) {
                this.pressCanvas(this.clickX, this.clickY);
            }
        });

        for (int b = 1; b <= 2; b++) {
            this.hitButton(cx, cy, cx + cs, cy + cs, b, () -> {
                this.otherPan = true;
                this.panLastX = (float)this.clickX;
                this.panLastY = (float)this.clickY;
            });
        }

        int px = wide ? x + w - panelW : x;
        int py = wide ? y : cy + cs + 4;
        int pw = panelW;
        int bh = full ? 14 : 11;
        float ts = full ? 0.8F : 0.62F;
        String fl = "Frame " + (a.frame + 1) + "/" + a.frames.size();
        this.smallButton(g, px, py, 14, bh, "<", 0xFF2A2A32, () -> {
            a.setFrame(a.frame - 1);
            this.pixelPlaying = false;
        });
        int gapL = px + 15;
        int gapR = px + pw / 2 - 15;
        if (this.font().width(fl) * ts * 0.8F > gapR - gapL - 2) {
            fl = a.frame + 1 + "/" + a.frames.size();
        }

        float fs = Math.min(ts, (float)(gapR - gapL - 2) / Math.max(1, this.font().width(fl)));
        this.centeredScaled(g, fl, (gapL + gapR) / 2, py + Math.round((bh - 7.0F * fs) / 2.0F), fs, -1);
        this.smallButton(g, px + pw / 2 - 14, py, 14, bh, ">", 0xFF2A2A32, () -> {
            a.setFrame(a.frame + 1);
            this.pixelPlaying = false;
        });
        int q = (pw / 2 - 6) / 3;
        this.smallButton(g, px + pw / 2 + 2, py, q, bh, "+Copy", 0xFF2A2A32, () -> {
            if (!a.addFrame(true)) {
                this.toast("Up to 24 frames");
            }

            a.save();
        });
        this.smallButton(g, px + pw / 2 + 4 + q, py, q, bh, "+New", 0xFF2A2A32, () -> {
            if (!a.addFrame(false)) {
                this.toast("Up to 24 frames");
            }

            a.save();
        });
        this.smallButton(g, px + pw / 2 + 6 + 2 * q, py, q, bh, "Del", 0xFF3A2328, () -> {
            a.deleteFrame();
            a.save();
        });
        py += bh + 3;
        this.smallButton(g, px, py, pw / 3 - 2, bh, this.pixelPlaying ? "Stop" : "Play", this.pixelPlaying ? 0xFFFF6F61 : 0xFF2A2A32, () -> {
            this.pixelPlaying = !this.pixelPlaying;
            if (this.pixelPlaying && a.sel != null) {
                a.clearSelection();
                a.save();
            }
        });
        this.smallButton(g, px + pw / 3, py, 12, bh, "-", 0xFF2A2A32, () -> {
            a.fps = Math.max(1, a.fps - 1);
            a.save();
        });
        String fpsLabel = a.fps + " fps";
        int fpsGap = pw / 3 - 26;
        if (this.font().width(fpsLabel) * ts * 0.8F > fpsGap) {
            fpsLabel = String.valueOf(a.fps);
        }

        float fps = Math.min(ts, (float)fpsGap / Math.max(1, this.font().width(fpsLabel)));
        this.centeredScaled(g, fpsLabel, px + pw / 3 + 12 + (pw / 3 - 24) / 2, py + Math.round((bh - 7.0F * fps) / 2.0F), fps, -1);
        this.smallButton(g, px + 2 * pw / 3 - 12, py, 12, bh, "+", 0xFF2A2A32, () -> {
            a.fps = Math.min(12, a.fps + 1);
            a.save();
        });
        this.smallButton(g, px + 2 * pw / 3 + 2, py, pw / 3 - 2, bh, "Onion", this.pixelOnion ? 0xFF3A3A6A : 0xFF2A2A32, () -> this.pixelOnion = !this.pixelOnion);
        py += bh + 3;
        Tool[] tools = Tool.values();
        int sizeW = Math.max(16, pw / 8);
        int tw = (pw - sizeW - 2 * tools.length) / tools.length;

        for (int i = 0; i < tools.length; i++) {
            Tool t = tools[i];
            this.smallButton(g, px + i * (tw + 2), py, tw, bh, t.label, this.pixelTool == t ? 0xFFFF6F61 : 0xFF2A2A32, () -> this.setTool(t));
        }

        int sx0 = px + tools.length * (tw + 2);
        this.smallButton(g, sx0, py, px + pw - sx0, bh, "Size " + this.pixelBrush, 0xFF2A2A32, () -> this.pixelBrush = this.pixelBrush % 3 + 1);
        py += bh + 3;
        int ew = (pw - 10) / 6;
        this.smallButton(g, px, py, ew, bh, "Undo", 0xFF2A2A32, () -> {
            if (a.undo()) {
                a.save();
            }
        });
        this.smallButton(g, px + ew + 2, py, ew, bh, "Redo", 0xFF2A2A32, () -> {
            if (a.redo()) {
                a.save();
            }
        });
        this.smallButton(g, px + 2 * (ew + 2), py, ew, bh, "Flip", 0xFF2A2A32, () -> {
            if (this.layerUsable(a)) {
                a.mirror();
                a.save();
            }
        });
        this.smallButton(g, px + 3 * (ew + 2), py, ew, bh, "Grid", this.pixelGrid ? 0xFF3A3A6A : 0xFF2A2A32, () -> this.pixelGrid = !this.pixelGrid);
        this.smallButton(
            g, px + 4 * (ew + 2), py, ew, bh, "Lyr " + (a.layer + 1), this.pixelLayers ? 0xFF3A3A6A : 0xFF2A2A32, () -> this.pixelLayers = !this.pixelLayers
        );
        this.smallButton(g, px + 5 * (ew + 2), py, pw - 5 * (ew + 2), bh, "New", 0xFF3A2328, () -> {
            List<PhoneUiBase.PopItem> sizes = new ArrayList<>();

            for (int s : PixelArt.SIZES) {
                sizes.add(new PhoneUiBase.PopItem(s + " x " + s, -1, () -> this.newArt(s)));
            }

            this.openPopup("New drawing", sizes);
        });
        py += bh + 4;
        int cols = 8;
        int sz = Math.max(6, Math.min(full ? 18 : 12, (pw - (cols - 1) * 2) / cols));
        int paletteH = (PIXEL_PALETTE.length + cols - 1) / cols * (sz + 2);
        if (this.pixelTool == Tool.SELECT) {
            this.drawSelectionActions(g, a, px, py, pw, bh);
            py += Math.max(paletteH, 2 * (bh + 3));
        } else {
            for (int i = 0; i < PIXEL_PALETTE.length; i++) {
                int c = PIXEL_PALETTE[i];
                int bx = px + i % cols * (sz + 2);
                int by = py + i / cols * (sz + 2);
                if (c == this.pixelColor) {
                    g.fill(bx - 1, by - 1, bx + sz + 1, by + sz + 1, -1);
                }

                g.fill(bx, by, bx + sz, by + sz, c);
                this.hit(bx, by, bx + sz, by + sz, () -> {
                    this.pixelColor = c;
                    if (this.pixelTool == Tool.ERASE || this.pixelTool == Tool.PICK || this.pixelTool == Tool.HAND) {
                        this.setTool(Tool.PEN);
                    }
                });
            }

            py += paletteH;
        }

        py += 2;
        if (full) {
            py += 4;
            int zw = (pw - 6) / 4;
            this.smallButton(g, px, py, zw, bh, "-", 0xFF2A2A32, () -> this.zoomBy(-1));
            this.centeredScaled(g, "x" + ZOOMS[this.pixelZoom], px + zw + 2 + zw / 2, py + Math.round((bh - 7.0F * ts) / 2.0F), ts, -1);
            this.smallButton(g, px + 2 * (zw + 2), py, zw, bh, "+", 0xFF2A2A32, () -> this.zoomBy(1));
            this.smallButton(g, px + 3 * (zw + 2), py, pw - 3 * (zw + 2), bh, "Fit", 0xFF2A2A32, () -> {
                this.pixelZoom = 0;
                this.viewCX = this.viewCY = Float.NaN;
            });
            py += bh + 6;
            this.button(g, px, py, pw, 16, "Post or save", 0xFFFF6F61, -1, () -> {
                this.pixelFull = false;
                this.go(PhoneUiBase.App.PIXEL_POST);
            });
            py += 20;
            this.button(g, px, py, pw, 16, "Back to the phone", 0xFF2A2A32, -1, () -> this.pixelFull = false);
            py += 24;

            for (String l : this.wrap(
                "Hold the mouse to draw. The wheel zooms; drag with the right button (or Hand) to move around. Arrow keys nudge the layer, or the selection.",
                (int)(pw / 0.6F)
            )) {
                g.textScaled(l, px, py, 0.6F, 0xFF9A9AA4);
                py += 7;
            }
        }

        if (this.pixelLayers) {
            this.drawLayersPanel(g, a, cx, cy, cs, bh);
        }
    }

    private void drawCanvas(Gfx g, PixelArt a, long now) {
        int vx = this.viewX;
        int vy = this.viewY;
        int vs = this.viewS;
        int n = a.size;
        g.fill(vx - 1, vy - 1, vx + vs + 1, vy + vs + 1, 0xFF4A4A55);
        g.fill(vx, vy, vx + vs, vy + vs, 0xFF26262C);
        g.scissor(vx, vy, vx + vs, vy + vs);
        if (this.canvasTex.prepare()) {
            g.image(this.canvasTex.id, this.canvasX, this.canvasY, this.canvasW, this.canvasW, 0, 0, n, n, n, n);
        }

        if (this.pixelGrid && this.canvasCell >= 6.0F && !this.pixelPlaying) {
            int i0 = Math.max(1, this.cellX(vx));
            int i1 = Math.min(n - 1, this.cellX(vx + vs) + 1);

            for (int i = i0; i <= i1; i++) {
                int gx = this.canvasX + i * this.canvasW / n;
                g.fill(gx, vy, gx + 1, vy + vs, 402653184);
            }

            int j0 = Math.max(1, this.cellY(vy));
            int j1 = Math.min(n - 1, this.cellY(vy + vs) + 1);

            for (int j = j0; j <= j1; j++) {
                int gy = this.canvasY + j * this.canvasW / n;
                g.fill(vx, gy, vx + vs, gy + 1, 402653184);
            }
        }

        PixelArt.Selection s = a.sel;
        if (s != null && !this.pixelPlaying) {
            int x1 = this.canvasX + s.x * this.canvasW / n;
            int y1 = this.canvasY + s.y * this.canvasW / n;
            int x2 = this.canvasX + (s.x + s.w) * this.canvasW / n - 1;
            int y2 = this.canvasY + (s.y + s.h) * this.canvasW / n - 1;
            int phase = (int)(now / 110L % 8L);
            ants(g, x1, y1, x2, y1, phase);
            ants(g, x2, y1, x2, y2, phase);
            ants(g, x2, y2, x1, y2, phase);
            ants(g, x1, y2, x1, y1, phase);
        }

        g.endScissor();
        if (this.pixelZoom > 0) {
            String z = "x" + ZOOMS[this.pixelZoom];
            g.textScaled(z, vx + 2, vy + 2, 0.5F, -1056964609);
        }
    }

    private static void ants(Gfx g, int x1, int y1, int x2, int y2, int phase) {
        int len = Math.max(Math.abs(x2 - x1), Math.abs(y2 - y1)) + 1;
        int dx = Integer.signum(x2 - x1);
        int dy = Integer.signum(y2 - y1);

        for (int t = -phase; t < len; t += 4) {
            int a = Math.max(0, t);
            int b = Math.min(len, t + 4);
            if (b > a) {
                boolean white = ((t + phase) / 4 & 1) == 0;
                int ax = x1 + dx * a;
                int ay = y1 + dy * a;
                int bx = x1 + dx * (b - 1);
                int by = y1 + dy * (b - 1);
                g.fill(Math.min(ax, bx), Math.min(ay, by), Math.max(ax, bx) + 1, Math.max(ay, by) + 1, white ? -1 : 0xFF000000);
            }
        }
    }

    private void drawSelectionActions(Gfx g, PixelArt a, int px, int py, int pw, int bh) {
        boolean has = a.sel != null;
        int bw = (pw - 6) / 4;
        String[] row1 = new String[]{"All", "Copy", "Cut", "Paste"};
        String[] row2 = new String[]{"Delete", "Flip H", "Flip V", "Done"};
        String[] act1 = new String[]{"ALL", "COPY", "CUT", "PASTE"};
        String[] act2 = new String[]{"DELETE", "FLIPH", "FLIPV", "CLEAR"};

        for (int r = 0; r < 2; r++) {
            for (int i = 0; i < 4; i++) {
                String act = (r == 0 ? act1 : act2)[i];

                boolean on = switch (act) {
                    case "ALL" -> true;
                    case "PASTE" -> PixelArt.canPaste();
                    default -> has;
                };
                int bx = px + i * (bw + 2);
                int w = i == 3 ? pw - 3 * (bw + 2) : bw;
                this.smallButton(
                    g,
                    bx,
                    py + r * (bh + 3),
                    w,
                    bh,
                    (r == 0 ? row1 : row2)[i],
                    on ? (!act.equals("DELETE") && !act.equals("CUT") ? 0xFF2A2A32 : 0xFF3A2328) : 0xFF1C1C22,
                    () -> this.selectionAction(act)
                );
            }
        }
    }

    void selectionAction(String act) {
        PixelArt a = this.art();
        switch (act) {
            case "ALL":
                a.selectAll();
                break;
            case "COPY":
                if (a.copySelection()) {
                    this.toast("Copied");
                }
                break;
            case "CUT":
                a.cutSelection();
                break;
            case "PASTE":
                if (!PixelArt.canPaste()) {
                    this.toast("Nothing copied yet");
                    return;
                }

                int[] cs = PixelArt.clipSize();
                a.paste(Math.round(this.viewCX - cs[0] / 2.0F), Math.round(this.viewCY - cs[1] / 2.0F));
                break;
            case "DELETE":
                a.deleteSelection();
                break;
            case "FLIPH":
                a.flipSelection(true);
                break;
            case "FLIPV":
                a.flipSelection(false);
                break;
            case "CLEAR":
                a.clearSelection();
                break;
            default:
                return;
        }

        a.save();
    }

    private void drawLayersPanel(Gfx g, PixelArt a, int x, int y, int s, int bh) {
        int rows = a.layers.size();
        int rh = bh + 2;
        int ph = Math.max(s, 12 + 8 * rh + bh + 6);
        int pw = s;
        roundRect(g, x - 1, y - 1, pw + 2, ph + 2, 4, 0xFF4A4A55);
        roundRect(g, x, y, pw, ph, 4, -199221208);
        this.hit(x, y, x + pw, y + ph, () -> {});

        for (int b = 1; b <= 2; b++) {
            this.hitButton(x, y, x + pw, y + ph, b, () -> {});
        }

        g.textScaled("Layers", x + 4, y + 3, 0.62F, -1);
        String count = rows + "/8";
        g.textScaled(count, x + pw - 4 - this.font().width(count) * 0.55F, y + 3.5F, 0.55F, 0xFF9A9AA4);
        int ry = y + 12;

        for (int r = 0; r < rows; r++) {
            int l = rows - 1 - r;
            PixelArt.Layer L = a.layers.get(l);
            boolean active = l == a.layer;
            roundRect(g, x + 2, ry, pw - 4, bh, 3, active ? 0xFF4A3A6A : 0xFF2A2A32);
            int bx = x + 4;
            int by = ry + (bh - 7) / 2;
            g.fill(bx, by, bx + 7, by + 7, 0xFF8E8E93);
            g.fill(bx + 1, by + 1, bx + 6, by + 6, L.visible ? 0xFFFF6F61 : 0xFF1C1C22);
            this.hit(x + 2, ry, x + 14, ry + bh, () -> a.setVisible(l, !a.layers.get(l).visible));
            String op = Math.round(L.opacity * 100 / 255.0F) + "%";
            int ow = 22;
            this.smallButton(g, x + pw - 3 - ow, ry + 1, ow, bh - 2, op, 0xFF1C1C22, () -> {
                int cur = a.layers.get(l).opacity;
                int next = OPACITIES[0];

                for (int ix = 0; ix < OPACITIES.length; ix++) {
                    if (cur >= OPACITIES[ix]) {
                        next = OPACITIES[(ix + 1) % OPACITIES.length];
                        break;
                    }
                }

                a.setOpacity(l, next);
                a.save();
            });
            int nx = x + 16;
            int nw = pw - 16 - ow - 6;
            float ns = 0.62F;
            g.textScaled(this.ellipsize(L.name, (int)(nw / ns)), nx, ry + (bh - 7.0F * ns) / 2.0F + 0.5F, ns, L.visible ? -1 : 0xFF9A9AA4);
            this.hit(nx, ry, nx + nw, ry + bh, () -> a.setLayer(l));
            ry += rh;
        }

        int by = y + ph - bh - 3;
        int bw = (pw - 4 - 8) / 5;
        String[] labels = new String[]{"+", "Del", "Up", "Down", "Done"};

        for (int i = 0; i < 5; i++) {
            int i0 = i;
            int bx = x + 2 + i * (bw + 2);
            int w = i == 4 ? x + pw - 2 - bx : bw;
            this.smallButton(g, bx, by, w, bh, labels[i], i == 1 ? 0xFF3A2328 : (i == 4 ? 0xFF3A3A6A : 0xFF2A2A32), () -> this.layerAction(i0));
        }
    }

    private void layerAction(int i) {
        PixelArt a = this.art();
        switch (i) {
            case 0:
                if (!a.addLayer()) {
                    this.toast("Up to 8 layers");
                    return;
                }
                break;
            case 1:
                if (a.layers.size() <= 1) {
                    this.toast("Cleared the only layer");
                }

                a.deleteLayer();
                break;
            case 2:
                a.moveLayer(1);
                break;
            case 3:
                a.moveLayer(-1);
                break;
            default:
                this.pixelLayers = false;
                return;
        }

        a.save();
    }

    private void setTool(Tool t) {
        if (t != Tool.SELECT && this.art().sel != null) {
            this.art().clearSelection();
            this.art().save();
        }

        this.pixelTool = t;
    }

    private boolean layerUsable(PixelArt a) {
        if (a.layers.get(a.layer).visible) {
            return true;
        }

        this.toast("This layer is hidden");
        return false;
    }

    private void smallButton(Gfx g, int x, int y, int w, int h, String label, int bg, Runnable r) {
        roundRect(g, x, y, w, h, Math.min(4, h / 2), bg);
        float s = Math.min(h >= 14 ? 0.8F : 0.62F, (float)(w - 3) / Math.max(1, this.font().width(label)));
        this.centeredScaled(g, label, x + w / 2, y + Math.round((h - 8.0F * s) / 2.0F) + 1, s, -1);
        this.hit(x, y, x + w, y + h, r);
    }

    void importPixel(String photoRel) {
        PixelArt a = this.art();
        Photos.async(() -> {
            try {
                BufferedImage img = Images.read(Photos.resolve(photoRel));
                int n = a.size;
                float sc = Math.min((float)n / img.getWidth(), (float)n / img.getHeight());
                int w = Math.max(1, Math.round(img.getWidth() * sc));
                int h = Math.max(1, Math.round(img.getHeight() * sc));
                BufferedImage small = new BufferedImage(n, n, 2);
                Graphics2D g = small.createGraphics();
                g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
                g.drawImage(img, (n - w) / 2, (n - h) / 2, w, h, null);
                g.dispose();
                int[] px = small.getRGB(0, 0, n, n, null, 0, n);

                for (int i = 0; i < px.length; i++) {
                    px[i] = px[i] >>> 24 < 100 ? 0 : px[i] | 0xFF000000;
                }

                Minecraft.getInstance().execute(() -> {
                    if (a.size == n) {
                        a.commitSelection();
                        a.checkpoint();

                        for (int y = 0; y < n; y++) {
                            for (int x = 0; x < n; x++) {
                                a.set(x, y, px[y * n + x]);
                            }
                        }

                        a.save();
                        this.toast("Picture added to this layer");
                    }
                });
            } catch (Exception e) {
                Minecraft.getInstance().execute(() -> this.toast("Couldn't use that picture"));
            }
        });
    }

    private void newArt(int size) {
        this.art = new PixelArt(size);
        this.art.save();
        this.pixelPlaying = false;
        this.pixelLayers = false;
        this.pixelZoom = 0;
        this.viewCX = this.viewCY = Float.NaN;
        this.drag = Drag.NONE;
        this.canvasFor = -1;
        this.toast("New " + size + " x " + size + " drawing");
    }

    private void paintAt(int x, int y, boolean start) {
        PixelArt a = this.art();
        if (x >= 0 && y >= 0 && x < a.size && y < a.size) {
            switch (this.pixelTool) {
                case PEN:
                case ERASE: {
                    int c = this.pixelTool == Tool.ERASE ? 0 : this.pixelColor;
                    if (start) {
                        if (!this.layerUsable(a)) {
                            return;
                        }

                        a.checkpoint();
                        this.drag = Drag.PAINT;
                        a.line(x, y, x, y, c, this.pixelBrush);
                    } else if (x != this.lastCellX || y != this.lastCellY) {
                        a.line(this.lastCellX < 0 ? x : this.lastCellX, this.lastCellY < 0 ? y : this.lastCellY, x, y, c, this.pixelBrush);
                    }

                    this.lastCellX = x;
                    this.lastCellY = y;
                    break;
                }
                case FILL: {
                    if (!start || !this.layerUsable(a)) {
                        return;
                    }

                    a.checkpoint();
                    a.fill(x, y, this.pixelColor);
                    a.save();
                    break;
                }
                case PICK: {
                    if (!start) {
                        return;
                    }

                    int c = a.get(x, y);
                    if (c >>> 24 == 0) {
                        c = a.shown(x, y);
                    }

                    if (c >>> 24 != 0) {
                        this.pixelColor = c | 0xFF000000;
                        this.pixelTool = Tool.PEN;
                    }
            }
            }
        } else {
            if (!start) {
                this.lastCellX = this.lastCellY = -1;
            }
        }
    }

    private void updateCanvas(PixelArt a, int shown) {
        if (a.version != this.canvasFor || shown != this.canvasFrameFor || this.pixelOnion != this.canvasOnionFor || this.pixelPlaying != this.canvasPlayFor) {
            this.canvasFor = a.version;
            this.canvasFrameFor = shown;
            this.canvasOnionFor = this.pixelOnion;
            this.canvasPlayFor = this.pixelPlaying;
            int n = a.size;
            int[] px = a.composite(shown);
            int[] out = new int[n * n];
            int[] onion = this.pixelOnion && !this.pixelPlaying && shown > 0 ? a.composite(shown - 1) : null;
            int check = Math.max(2, n / 16);

            for (int y = 0; y < n; y++) {
                for (int x = 0; x < n; x++) {
                    int i = y * n + x;
                    int c = px[i];
                    int bg = (x / check + y / check & 1) == 0 ? 0xFFE8E8EE : 0xFFD0D0D8;
                    if (onion != null && onion[i] >>> 24 != 0) {
                        bg = lerpColor(bg, onion[i] | 0xFF000000, 0.3F);
                    }

                    out[i] = c >>> 24 == 0 ? bg : (c >>> 24 == 255 ? c : PixelArt.over(bg, c, 255));
                }
            }

            this.canvasTex.setArgb(out, n, n);
        }
    }

    boolean pixelKey(int key) {
        if (this.app != PhoneUiBase.App.PIXEL) {
            return false;
        }

        PixelArt a = this.art();
        boolean sel = a.sel != null;
        switch (key) {
            case 67:
            case 86:
            case 88:
            case 259:
            case 261:
                if (this.pixelTool != Tool.SELECT || !sel && key != 86) {
                    return false;
                }
                this.selectionAction(switch (key) {
                    case 67 -> "COPY";
                    case 86 -> "PASTE";
                    case 88 -> "CUT";
                    default -> "DELETE";
                });
                break;
            case 89:
                a.redo();
                break;
            case 90:
                a.undo();
                break;
            case 262:
                this.nudge(a, sel, 1, 0);
                break;
            case 263:
                this.nudge(a, sel, -1, 0);
                break;
            case 264:
                this.nudge(a, sel, 0, 1);
                break;
            case 265:
                this.nudge(a, sel, 0, -1);
                break;
            default:
                return false;
        }

        a.save();
        return true;
    }

    private void nudge(PixelArt a, boolean sel, int dx, int dy) {
        if (sel) {
            a.moveSelection(dx, dy);
        } else {
            a.shift(dx, dy);
        }
    }

    @Override
    void onLeave(PhoneUiBase.App from) {
        super.onLeave(from);
        if (from == PhoneUiBase.App.PIXEL && this.art != null) {
            this.pixelFull = false;
            this.pixelLayers = false;
            this.drag = Drag.NONE;
            this.otherPan = false;
            this.art.commitSelection();
            this.art.save();
        }
    }

    void drawPixelPost(Gfx g) {
        int top = this.header(g, "Post or save", true);
        PixelArt a = this.art();
        int x = this.sx + 6;
        int w = this.sw - 12;
        int y = top + 5;
        int size = Math.min(w, 80);
        int cell = Math.max(1, size / a.size);
        int ps = cell * a.size;
        int pxl = this.sx + (this.sw - ps) / 2;
        this.updateCanvas(a, a.playing(System.currentTimeMillis()));
        g.fill(pxl - 1, y - 1, pxl + ps + 1, y + ps + 1, 0xFF4A4A55);
        if (this.canvasTex.prepare()) {
            g.image(this.canvasTex.id, pxl, y, ps, ps, 0, 0, a.size, a.size, a.size, a.size);
        }

        this.canvasFor = -1;
        y += ps + 4;
        this.centeredScaled(
            g,
            a.size + " x " + a.size + (a.frames.size() > 1 ? ", " + a.frames.size() + " frames at " + a.fps + " fps" : ""),
            this.sx + this.sw / 2,
            y,
            0.6F,
            0xFF9A9AA4
        );
        y += 10;
        this.button(g, x, y, w, 15, a.frames.size() > 1 ? "Post the animation to Mine" : "Post to Mine", 0xFF00C2A8, -1, () -> {
            this.openEditor(a.toClip(this.pixelBackground & 16777215));
            this.mineSoundOn = false;
        });
        y += 18;
        g.textScaled("Video background", x, y + 2, 0.6F, 0xFF9A9AA4);
        int[] bgs = new int[]{0xFF101018, -1, 0xFF2F7CF6, 0xFF34C759, 0xFFFFB800, 0xFFFF8FB8};

        for (int i = 0; i < bgs.length; i++) {
            int c = bgs[i];
            int bx = x + w - (bgs.length - i) * 11;
            if (c == this.pixelBackground) {
                g.fill(bx - 1, y - 1, bx + 10, y + 10, -1);
            }

            g.fill(bx, y, bx + 9, y + 9, c);
            this.hit(bx, y, bx + 9, y + 9, () -> this.pixelBackground = c);
        }

        y += 14;
        this.button(g, x, y, w, 15, "Post to the Blog (this frame)", 0xFF5AC8FA, -1, () -> {
            String rel = this.savePng(a, a.frame);
            if (rel != null) {
                this.blogPhoto = rel;
                this.go(PhoneUiBase.App.BLOG_WRITE);
            }
        });
        y += 18;
        this.button(g, x, y, w, 15, "Save to Photos", 0xFF3A3A42, -1, () -> {
            if (this.savePng(a, a.frame) != null) {
                this.toast("Saved to Photos");
            }
        });
        y += 20;

        for (String l : this.wrap(
            "Mine gets the whole animation as a looping video. The Blog and Photos get the frame you're on as a picture.", (int)(w / 0.55F)
        )) {
            g.textScaled(l, x, y, 0.55F, 0xFF5E5E68);
            y += 7;
        }
    }

    String savePng(PixelArt a, int frame) {
        try {
            int scale = Math.max(1, 384 / a.size);
            BufferedImage img = a.image(frame, scale, 16777215);
            Files.createDirectories(Photos.dir());
            String name = "PL_pixel_" + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd_HH.mm.ss.SSS")) + ".png";
            ImageIO.write(img, "png", Photos.dir().resolve(name).toFile());
            Photos.refresh();
            dev.thephonemod.games.Rewards.count("art_posts");
            return name;
        } catch (Exception e) {
            ThePhoneMod.LOG.warn("The Phone Mod: couldn't save a drawing", e);
            this.toast("Couldn't save the picture");
            return null;
        }
    }

    public void debugPixelPaint(int x, int y, int color) {
        this.pixelColor = color;
        this.pixelTool = Tool.PEN;
        this.paintAt(x, y, true);
        this.drag = Drag.NONE;
        this.lastCellX = this.lastCellY = -1;
        this.art().save();
    }

    public void debugPixelTool(String tool) {
        this.setTool(Tool.valueOf(tool));
    }

    public void debugPixelFull(boolean on) {
        this.pixelFull = on;
    }

    public int[] debugPixelCanvas() {
        return new int[]{this.canvasX, this.canvasY, Math.round(this.canvasCell)};
    }

    public double[] debugCellPoint(int x, int y) {
        int n = this.art().size;
        return new double[]{this.canvasX + (x + 0.5) * this.canvasW / n, this.canvasY + (y + 0.5) * this.canvasW / n};
    }

    public float[] debugPixelView() {
        return new float[]{this.viewX, this.viewY, this.viewS, ZOOMS[this.pixelZoom], this.canvasCell, this.canvasX, this.canvasY};
    }

    public PixelArt debugArt() {
        return this.art();
    }

    public void debugNewArt(int size) {
        this.newArt(size);
    }

    public void debugPixelPlaying(boolean on) {
        this.pixelPlaying = on;
    }

    public void debugFillRect(int x0, int y0, int x1, int y1, int color) {
        PixelArt a = this.art();
        a.commitSelection();
        a.checkpoint();

        for (int y = y0; y <= y1; y++) {
            for (int x = x0; x <= x1; x++) {
                a.set(x, y, color);
            }
        }

        a.save();
    }

    public boolean debugAddLayer() {
        boolean ok = this.art().addLayer();
        this.art().save();
        return ok;
    }

    public void debugPixelLayer(int l) {
        this.art().setLayer(l);
    }

    public void debugLayerVisible(int l, boolean on) {
        this.art().setVisible(l, on);
        this.art().save();
    }

    public void debugLayersPanel(boolean on) {
        this.pixelLayers = on;
    }

    public void debugSelection(String act) {
        this.selectionAction(act);
    }

    public void debugSelect(int x0, int y0, int x1, int y1) {
        this.art().select(x0, y0, x1, y1);
    }

    public void debugZoom(int dir) {
        this.zoomBy(dir);
    }

    private enum Drag {
        NONE,
        PAINT,
        SELECT,
        MOVE,
        PAN;
    }

    enum Tool {
        PEN("Pen"),
        ERASE("Erase"),
        FILL("Fill"),
        PICK("Pick"),
        SELECT("Select"),
        HAND("Hand");

        final String label;

        Tool(String l) {
            this.label = l;
        }
    }
}
