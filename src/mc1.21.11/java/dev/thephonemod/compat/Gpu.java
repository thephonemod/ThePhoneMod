package dev.thephonemod.compat;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.textures.GpuSampler;
import dev.thephonemod.mixin.GameRendererAccessor;
import com.mojang.blaze3d.vertex.PoseStack;
import dev.thephonemod.ui.Gfx;
import java.nio.ByteOrder;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.render.GuiRenderer;
import net.minecraft.client.gui.render.state.GuiRenderState;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.fog.FogRenderer.FogMode;

public final class Gpu {
    static final int SHADER_SCREEN = 1;

    private Gpu() {
    }

    static TextureTarget target(String label, int w, int h) {
        return new TextureTarget(label, w, h, true);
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
        RenderSystem.getDevice().createCommandEncoder().clearColorAndDepthTextures(t.getColorTexture(), 0, t.getDepthTexture(), 1.0);
    }

    static GpuSampler smooth() {
        return RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR);
    }

    public static boolean exists(RenderTarget t) {
        return t.getColorTexture() != null;
    }

    public static boolean readable(RenderTarget t) {
        return t.getColorTexture().getFormat().pixelSize() == 4;
    }

    // How much memory copying this many bytes out of a picture takes: this version wants to be able to fit all of it
    public static long room(RenderTarget from, long bytes) {
        return 4L * from.width * from.height + bytes;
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

            try (var view = RenderSystem.getDevice().createCommandEncoder().mapBuffer(this.buffer.slice(0L, 4L * count), true, false)) {
                view.data().order(ByteOrder.LITTLE_ENDIAN).asIntBuffer().get(px, 0, count);
            }

            return px;
        }
    }

    static final class Canvas {
        private final GuiRenderState state = new GuiRenderState();
        private final GuiRenderer renderer;

        Canvas() {
            Minecraft mc = Minecraft.getInstance();
            GameRenderer game = mc.gameRenderer;
            this.renderer = new GuiRenderer(
                this.state, mc.renderBuffers().bufferSource(), game.getSubmitNodeStorage(), game.getFeatureRenderDispatcher(), List.of()
            );
        }

        void draw(Consumer<Gfx> what, Runnable before, Runnable after) {
            Minecraft mc = Minecraft.getInstance();
            this.state.reset();
            what.accept(new GfxImpl(new GuiGraphics(mc, this.state, -1, -1)));
            before.run();

            try {
                this.renderer.render(((GameRendererAccessor)mc.gameRenderer).thephonemod$fogRenderer().getBuffer(FogMode.NONE));
            } finally {
                after.run();
            }

            this.renderer.incrementFrameNumber();
        }
    }
}
