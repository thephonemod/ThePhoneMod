package dev.thephonemod.compat;

import com.mojang.renderpearl.api.textures.GpuTexture;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import java.util.function.Supplier;
import net.dimaskama.mcef.api.MCEFBrowser;
import net.minecraft.client.renderer.texture.AbstractTexture;

final class McefTexture extends AbstractTexture {
    private final Supplier<MCEFBrowser> browser;

    McefTexture(Supplier<MCEFBrowser> browser) {
        this.browser = browser;
        this.sampler = Gpu.smooth();
    }

    @Override
    public GpuTexture getTexture() {
        MCEFBrowser b = this.browser.get();
        return b == null ? null : b.getTexture();
    }

    @Override
    public GpuTextureView getTextureView() {
        MCEFBrowser b = this.browser.get();
        return b == null ? null : b.getTextureView();
    }

    @Override
    public void close() {
    }
}
