package dev.thephonemod.compat;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.GpuFormat;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.textures.FilterMode;
import com.mojang.renderpearl.api.textures.GpuSampler;
import com.mojang.blaze3d.vertex.PoseStack;
import dev.thephonemod.ui.Gfx;
import java.nio.ByteOrder;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.render.GuiRenderer;
import net.minecraft.client.renderer.state.gui.GuiRenderState;
import org.joml.Vector4f;

public final class Gpu {
    static final int SHADER_SCREEN = 1;

    private Gpu() {
    }

    static TextureTarget target(String label, int w, int h) {
        return new TextureTarget(label, w, h, GpuFormat.RGBA8_UNORM, GpuFormat.D32_FLOAT);
    }

    static void resize(RenderTarget t, int w, int h) {
        t.resize(w, h);
    }

    static void submit(SubmitNodeCollector to, PoseStack pose, RenderType type, SubmitNodeCollector.CustomGeometryRenderer what) {
        to.submitCustomGeometry(pose, type, what);
    }

    static final class TargetTexture extends AbstractTexture {
        void use(TextureTarget t) {
            this.texture = t.getColorTexture();
            this.textureView = t.getColorTextureView();
            this.sampler = smooth();
        }

        @Override
        public void close() {
        }
    }

    static void clear(RenderTarget t) {
        RenderSystem.getDevice().createCommandEncoder().clearColorAndDepthTextures(t.getColorTexture(), new Vector4f(0.0F, 0.0F, 0.0F, 0.0F), t.getDepthTexture(), 1.0);
    }

    static GpuSampler smooth() {
        return RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR);
    }

    public static boolean exists(RenderTarget t) {
        return t.getColorTexture() != null;
    }

    public static boolean readable(RenderTarget t) {
        return t.getColorTexture().getFormat().blockSize() == 4;
    }

    // How much memory copying this many bytes out of a picture takes
    public static long room(RenderTarget from, long bytes) {
        return bytes;
    }

    public static final class Pixels {
        private final GpuBuffer buffer;

        public Pixels(String label, long bytes) {
            this.buffer = RenderSystem.getDevice().createBuffer(() -> label, GpuBuffer.USAGE_MAP_READ | GpuBuffer.USAGE_COPY_DST, bytes);
        }

        public long size() {
            return this.buffer.size();
        }

        public boolean closed() {
            return this.buffer.isClosed();
        }

        public void close() {
            this.buffer.close();
        }

        public void copy(RenderTarget from, long offset, int x, int y, int w, int h, Runnable then) {
            RenderSystem.getDevice().createCommandEncoder().copyTextureToBuffer(from.getColorTexture(), this.buffer, offset, then, 0, x, y, w, h);
        }

        public int[] read(int count) {
            int[] px = new int[count];

            try (var view = this.buffer.map(true, false)) {
                view.data().order(ByteOrder.LITTLE_ENDIAN).asIntBuffer().get(px, 0, count);
            }

            return px;
        }
    }

    static final class Canvas {
        private final GuiRenderState state = new GuiRenderState();
        private final GuiRenderer renderer;

        Canvas() {
            this.renderer = new GuiRenderer(this.state, Minecraft.getInstance().gameRenderer.featureRenderDispatcher(), List.of());
        }

        void draw(Consumer<Gfx> what, Runnable before, Runnable after) {
            this.state.reset();
            what.accept(new GfxImpl(new GuiGraphicsExtractor(Minecraft.getInstance(), this.state, -1, -1)));
            before.run();

            try {
                this.renderer.render();
            } finally {
                after.run();
            }

            this.renderer.endFrame();
        }
    }
}
