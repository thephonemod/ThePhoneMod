package dev.thephonemod.compat;

import dev.thephonemod.media.WebView;
import net.dimaskama.mcef.api.MCEFApi;
import net.dimaskama.mcef.api.MCEFBrowser;
import net.dimaskama.mcef.api.MCEFApi.Initialization;
import net.minecraft.client.Minecraft;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.MouseButtonInfo;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.resources.Identifier;
import org.cef.browser.CefBrowser;
import org.cef.network.CefRequest;
import org.cef.network.CefRequest.ReferrerPolicy;

final class McefPlayer implements WebView.Backend {
    private final Identifier id;
    private MCEFBrowser browser;
    private boolean registered;
    private final AbstractTexture texture = new McefTexture(() -> this.browser);
    private String pendingUrl;
    private String pendingReferrer;
    private long createdAt;
    private int tries;

    McefPlayer() {
        this("webview");
    }

    McefPlayer(String texture) {
        this.id = (Identifier)Compat.textureId(texture);
    }

    @Override
    public String status() {
        Initialization init = MCEFApi.initialize();
        if (!init.isDone()) {
            return "Downloading the video player... " + Math.round(init.getPercentage() * (init.getPercentage() <= 1.0F ? 100 : 1)) + "%";
        } else {
            return init.getFuture().isCompletedExceptionally() ? "The video player couldn't start (see the log)" : null;
        }
    }

    @Override
    public void open(String url, String referrer, int width, int height) {
        if (this.browser != null) {
            this.pendingUrl = url;
            this.pendingReferrer = referrer;
            this.createdAt = System.currentTimeMillis() - 400L;
            this.tries = 0;
            this.navigate();
        } else {
            this.pendingUrl = url;
            this.pendingReferrer = referrer;
            this.createdAt = System.currentTimeMillis();
            this.tries = 0;
            url = "about:blank";
            this.browser = MCEFApi.getInstance().createBrowser(url, false);
            this.browser.resize(width, height);
            if (!this.registered) {
                Minecraft.getInstance().getTextureManager().register(this.id, this.texture);
                this.registered = true;
            }
        }
    }

    @Override
    public void close() {
        this.pendingUrl = null;
        if (this.browser != null) {
            this.browser.close();
            this.browser = null;
        }
    }

    private void navigate() {
        if (this.pendingUrl != null && this.browser != null) {
            CefBrowser cef = this.browser.getCefBrowser();
            long age = System.currentTimeMillis() - this.createdAt;
            if (this.tries > 0 && cef.getURL() != null && !cef.getURL().isEmpty() && !cef.getURL().startsWith("about:")) {
                this.pendingUrl = null;
            } else if (age >= 400L + this.tries * 2500L && this.tries < 3) {
                this.tries++;
                CefRequest req = CefRequest.create();
                req.setURL(this.pendingUrl);
                if (this.pendingReferrer != null) {
                    req.setReferrer(this.pendingReferrer, ReferrerPolicy.REFERRER_POLICY_DEFAULT);
                }

                cef.loadRequest(req);
            }
        }
    }

    @Override
    public Object texture() {
        this.navigate();
        MCEFBrowser b = this.browser;
        return b != null && b.getTextureView() != null ? this.id : null;
    }

    @Override
    public void click(int x, int y) {
        MCEFBrowser b = this.browser;
        if (b != null) {
            MouseButtonEvent e = new MouseButtonEvent(x, y, new MouseButtonInfo(Input.LEFT_BUTTON, 0));
            b.onMouseMoved(x, y);
            b.onMouseClicked(e, false);
            b.onMouseReleased(e);
        }
    }

    @Override
    public void script(String js) {
        if (this.browser != null) {
            this.browser.getCefBrowser().executeJavaScript(js, "", 0);
        }
    }

    private CefBrowser cef() {
        MCEFBrowser b = this.browser;
        return b == null ? null : b.getCefBrowser();
    }

    @Override
    public void back() {
        CefBrowser c = this.cef();
        if (c != null) {
            c.goBack();
        }
    }

    @Override
    public void forward() {
        CefBrowser c = this.cef();
        if (c != null) {
            c.goForward();
        }
    }

    @Override
    public void reload() {
        CefBrowser c = this.cef();
        if (c != null) {
            c.reload();
        }
    }

    @Override
    public void stopLoading() {
        CefBrowser c = this.cef();
        if (c != null) {
            c.stopLoad();
        }
    }

    @Override
    public boolean canGoBack() {
        CefBrowser c = this.cef();
        return c != null && c.canGoBack();
    }

    @Override
    public boolean canGoForward() {
        CefBrowser c = this.cef();
        return c != null && c.canGoForward();
    }

    @Override
    public boolean loading() {
        CefBrowser c = this.cef();
        return c != null && (this.pendingUrl != null || c.isLoading());
    }

    @Override
    public String url() {
        CefBrowser c = this.cef();
        return c == null ? null : c.getURL();
    }

    @Override
    public void resize(int width, int height) {
        if (this.browser != null) {
            this.browser.resize(width, height);
        }
    }

    @Override
    public void press(int x, int y) {
        MCEFBrowser b = this.browser;
        if (b != null) {
            MouseButtonEvent e = new MouseButtonEvent(x, y, new MouseButtonInfo(Input.LEFT_BUTTON, 0));
            b.onMouseMoved(x, y);
            b.onMouseClicked(e, false);
        }
    }

    @Override
    public void drag(int x, int y) {
        MCEFBrowser b = this.browser;
        if (b != null) {
            b.onMouseMoved(x, y);
        }
    }

    @Override
    public void release(int x, int y) {
        MCEFBrowser b = this.browser;
        if (b != null) {
            MouseButtonEvent e = new MouseButtonEvent(x, y, new MouseButtonInfo(Input.LEFT_BUTTON, 0));
            b.onMouseReleased(e);
        }
    }

    @Override
    public void zoom(double level) {
        CefBrowser c = this.cef();
        if (c != null) {
            c.setZoomLevel(level);
        }
    }
}
