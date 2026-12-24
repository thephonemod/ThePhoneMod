package net.dimaskama.mcef.api;

import com.mojang.renderpearl.api.textures.GpuTexture;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import net.minecraft.client.input.MouseButtonEvent;
import org.cef.browser.CefBrowser;

public interface MCEFBrowser {
    void close();

    CefBrowser getCefBrowser();

    GpuTexture getTexture();

    GpuTextureView getTextureView();

    void onMouseClicked(MouseButtonEvent event, boolean doubled);

    void onMouseMoved(int x, int y);

    void onMouseReleased(MouseButtonEvent event);

    void resize(int width, int height);
}
