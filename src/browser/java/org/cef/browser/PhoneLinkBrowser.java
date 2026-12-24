package org.cef.browser;

import java.awt.Component;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.event.MouseEvent;
import java.awt.event.MouseWheelEvent;
import java.awt.image.BufferedImage;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;
import org.cef.CefBrowserSettings;
import org.cef.CefClient;
import org.cef.callback.CefDragData;
import org.cef.handler.CefRenderHandler;
import org.cef.handler.CefScreenInfo;

public final class PhoneLinkBrowser extends CefBrowser_N implements CefRenderHandler {
    private static final Component SOURCE = new Component() {
    };
    private final Painter painter;
    private volatile int width;
    private volatile int height;
    private volatile double scale;
    private volatile boolean focused;
    private int[] page = new int[0];
    private int pageW;
    private int pageH;
    private int[] shown = new int[0];
    private volatile Rectangle menu;
    private volatile boolean menuOpen;
    private int[] menuPixels = new int[0];
    private int menuW;
    private int menuH;

    public PhoneLinkBrowser(CefClient client, String url, int width, int height, double scale, int fps, CefRequestContext context, Painter painter) {
        super(client, url, context, null, null, settings(fps));
        this.width = width;
        this.height = height;
        this.scale = scale;
        this.painter = painter;
    }

    private static CefBrowserSettings settings(int fps) {
        CefBrowserSettings s = new CefBrowserSettings();
        s.windowless_frame_rate = fps;
        return s;
    }

    @Override
    public void createImmediately() {
        if (this.getNativeRef("CefBrowser") == 0L) {
            this.createBrowser(this.getClient(), 0L, this.getUrl(), true, false, null, this.getRequestContext());
        }
    }

    // JCEF answers onGotFocus by setting focus again, which recurses until the stack overflows. Allow it once.
    @Override
    public void setFocus(boolean on) {
        if (on != this.focused) {
            this.focused = on;
            super.setFocus(on);
        }
    }

    public void resize(int w, int h) {
        this.resize(w, h, this.scale);
    }

    public void resize(int w, int h, double scale) {
        this.width = w;
        this.height = h;
        this.scale = scale;
        this.wasResized(w, h);
    }

    public void repaint() {
        this.invalidate();
    }

    private void mouse(int id, int held, int x, int y, int clicks) {
        boolean button = id == MouseEvent.MOUSE_PRESSED || id == MouseEvent.MOUSE_RELEASED;
        this.sendMouseEvent(new MouseEvent(SOURCE, id, System.currentTimeMillis(), held, x, y, clicks, false, button || held != 0 ? 1 : 0));
    }

    public void click(int x, int y) {
        this.press(x, y);
        this.release(x, y);
    }

    public void press(int x, int y) {
        this.mouse(MouseEvent.MOUSE_MOVED, 0, x, y, 0);
        this.mouse(MouseEvent.MOUSE_PRESSED, MouseEvent.BUTTON1_DOWN_MASK, x, y, 1);
    }

    public void drag(int x, int y) {
        this.mouse(MouseEvent.MOUSE_DRAGGED, MouseEvent.BUTTON1_DOWN_MASK, x, y, 0);
    }

    public void release(int x, int y) {
        this.mouse(MouseEvent.MOUSE_RELEASED, 0, x, y, 1);
    }

    public void wheel(int x, int y, int amount) {
        this.sendMouseWheelEvent(
            new MouseWheelEvent(SOURCE, MouseEvent.MOUSE_WHEEL, System.currentTimeMillis(), 0, x, y, 0, false, 0, Math.abs(amount), amount > 0 ? 1 : -1)
        );
    }

    @Override
    public Component getUIComponent() {
        return null;
    }

    @Override
    public CefRenderHandler getRenderHandler() {
        return this;
    }

    @Override
    protected CefBrowser_N createDevToolsBrowser(CefClient client, String url, CefRequestContext context, CefBrowser_N parent, Point inspectAt) {
        return null;
    }

    @Override
    public CompletableFuture<BufferedImage> createScreenshot(boolean nativeResolution) {
        return CompletableFuture.failedFuture(new UnsupportedOperationException());
    }

    @Override
    public Rectangle getViewRect(CefBrowser browser) {
        return new Rectangle(0, 0, this.width, this.height);
    }

    @Override
    public boolean getScreenInfo(CefBrowser browser, CefScreenInfo info) {
        Rectangle all = new Rectangle(0, 0, this.width, this.height);
        info.Set(this.scale, 32, 8, false, all, all);
        return true;
    }

    @Override
    public Point getScreenPoint(CefBrowser browser, Point viewPoint) {
        return viewPoint;
    }

    public boolean menuAt(int x, int y) {
        Rectangle r = this.menu;
        return this.menuOpen && r != null && (x < 0 || r.contains(x, y));
    }

    @Override
    public void onPopupShow(CefBrowser browser, boolean show) {
        this.menuOpen = show;
        if (!show) {
            this.menu = null;
            synchronized (this) {
                this.menuW = this.menuH = 0;
            }

            this.invalidate();
        }
    }

    @Override
    public void onPopupSize(CefBrowser browser, Rectangle size) {
        this.menu = new Rectangle(size);
    }

    @Override
    public synchronized void onPaint(CefBrowser browser, boolean popup, Rectangle[] dirty, ByteBuffer buffer, int w, int h) {
        int n = w * h;
        if (w <= 0 || h <= 0 || buffer.capacity() / 4 < n) {
            return;
        }

        int[] into = popup ? this.menuPixels : this.page;
        if (into.length != n) {
            into = new int[n];
        }

        buffer.duplicate().order(ByteOrder.LITTLE_ENDIAN).asIntBuffer().get(into, 0, n);
        if (popup) {
            this.menuPixels = into;
            this.menuW = w;
            this.menuH = h;
        } else {
            this.page = into;
            this.pageW = w;
            this.pageH = h;
        }

        Rectangle at = this.menu;
        if (!this.menuOpen || at == null || this.menuW == 0 || this.pageW == 0) {
            if (!popup) {
                this.painter.paint(this.page, this.pageW, this.pageH);
            }

            return;
        }

        if (this.shown.length != this.page.length) {
            this.shown = new int[this.page.length];
        }

        System.arraycopy(this.page, 0, this.shown, 0, this.page.length);
        int x0 = (int)Math.round(at.x * this.scale);
        int y0 = (int)Math.round(at.y * this.scale);
        int from = Math.max(0, -x0);
        int width = Math.min(this.menuW, this.pageW - x0) - from;

        for (int y = Math.max(0, -y0); y < this.menuH && y + y0 < this.pageH && width > 0; y++) {
            System.arraycopy(this.menuPixels, y * this.menuW + from, this.shown, (y + y0) * this.pageW + x0 + from, width);
        }

        this.painter.paint(this.shown, this.pageW, this.pageH);
    }

    @Override
    public void addOnPaintListener(Consumer<CefPaintEvent> listener) {
    }

    @Override
    public void setOnPaintListener(Consumer<CefPaintEvent> listener) {
    }

    @Override
    public void removeOnPaintListener(Consumer<CefPaintEvent> listener) {
    }

    @Override
    public boolean onCursorChange(CefBrowser browser, int cursorType) {
        return true;
    }

    @Override
    public boolean startDragging(CefBrowser browser, CefDragData dragData, int mask, int x, int y) {
        return false;
    }

    @Override
    public void updateDragCursor(CefBrowser browser, int operation) {
    }

    public interface Painter {
        void paint(int[] argb, int width, int height);
    }
}
