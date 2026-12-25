package dev.thephonemod.compat;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.platform.Window;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexSorting;
import dev.thephonemod.ui.Gfx;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.ArrayDeque;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.server.packs.resources.ResourceManager;
import org.joml.Matrix4f;
import org.joml.Matrix4fStack;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;
import org.lwjgl.opengl.GL15;
import org.lwjgl.opengl.GL21;
import org.lwjgl.opengl.GL30;
import org.lwjgl.opengl.GL32;

public final class Gpu {
    // The glowing layers are far too bright here
    static final int SHADER_SCREEN = 0;
    private static final ArrayDeque<Copy> COPIES = new ArrayDeque<>();

    private Gpu() {
    }

    private record Copy(long fence, Runnable then) {
    }

    static TextureTarget target(String label, int w, int h) {
        TextureTarget t = new TextureTarget(w, h, true, Minecraft.ON_OSX);
        t.setClearColor(0.0F, 0.0F, 0.0F, 0.0F);
        return t;
    }

    static void resize(RenderTarget t, int w, int h) {
        t.resize(w, h, Minecraft.ON_OSX);
    }

    static void clear(RenderTarget t) {
        t.clear(Minecraft.ON_OSX);
    }

    static void smooth(AbstractTexture t) {
        t.setFilter(true, false);
        GlStateManager._texParameter(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, GL12.GL_CLAMP_TO_EDGE);
        GlStateManager._texParameter(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, GL12.GL_CLAMP_TO_EDGE);
    }

    static void submit(MultiBufferSource to, PoseStack pose, RenderType type, BiConsumer<PoseStack.Pose, VertexConsumer> what) {
        what.accept(pose.last(), to.getBuffer(type));
    }

    public static boolean exists(RenderTarget t) {
        return t.getColorTextureId() > 0;
    }

    public static boolean readable(RenderTarget t) {
        return exists(t);
    }

    public static long room(RenderTarget from, long bytes) {
        return bytes;
    }

    // Runs what was waiting for a copy that is done by now
    static void poll() {
        while (!COPIES.isEmpty()) {
            Copy c = COPIES.peekFirst();
            int state = GL32.glClientWaitSync(c.fence, 0, 0L);
            if (state == GL32.GL_TIMEOUT_EXPIRED) {
                return;
            }

            COPIES.pollFirst();
            GL32.glDeleteSync(c.fence);
            c.then.run();
        }
    }

    static final class TargetTexture extends AbstractTexture {
        void use(TextureTarget t) {
            this.id = t.getColorTextureId();
            smooth(this);
        }

        @Override
        public void setFilter(boolean blur, boolean mipmap) {
            super.setFilter(true, false);
        }

        @Override
        public void load(ResourceManager resources) {
        }

        @Override
        public void releaseId() {
        }
    }

    public static final class Pixels {
        private final long size;
        private int buffer;

        public Pixels(String label, long bytes) {
            this.size = bytes;
            this.buffer = GL15.glGenBuffers();
            GL15.glBindBuffer(GL21.GL_PIXEL_PACK_BUFFER, this.buffer);
            GL15.glBufferData(GL21.GL_PIXEL_PACK_BUFFER, bytes, GL15.GL_STREAM_READ);
            GL15.glBindBuffer(GL21.GL_PIXEL_PACK_BUFFER, 0);
        }

        public long size() {
            return this.size;
        }

        public boolean closed() {
            return this.buffer == 0;
        }

        public void close() {
            GL15.glDeleteBuffers(this.buffer);
            this.buffer = 0;
        }

        public void copy(RenderTarget from, long offset, int x, int y, int w, int h, Runnable then) {
            int was = GL11.glGetInteger(GL30.GL_READ_FRAMEBUFFER_BINDING);
            GlStateManager._glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, from.frameBufferId);
            GL15.glBindBuffer(GL21.GL_PIXEL_PACK_BUFFER, this.buffer);
            GlStateManager._pixelStore(GL11.GL_PACK_ROW_LENGTH, 0);
            GlStateManager._pixelStore(GL11.GL_PACK_SKIP_ROWS, 0);
            GlStateManager._pixelStore(GL11.GL_PACK_SKIP_PIXELS, 0);
            GlStateManager._pixelStore(GL11.GL_PACK_ALIGNMENT, 4);
            GL11.glReadPixels(x, y, w, h, GL11.GL_RGBA, GL11.GL_UNSIGNED_BYTE, offset);
            GL15.glBindBuffer(GL21.GL_PIXEL_PACK_BUFFER, 0);
            GlStateManager._glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, was);
            COPIES.addLast(new Copy(GL32.glFenceSync(GL32.GL_SYNC_GPU_COMMANDS_COMPLETE, 0), then));
        }

        public int[] read(int count) {
            int[] px = new int[count];
            GL15.glBindBuffer(GL21.GL_PIXEL_PACK_BUFFER, this.buffer);

            try {
                ByteBuffer b = GL30.glMapBufferRange(GL21.GL_PIXEL_PACK_BUFFER, 0L, 4L * count, GL30.GL_MAP_READ_BIT);
                if (b == null) {
                    throw new IllegalStateException("Could not read the picture back");
                }

                b.order(ByteOrder.LITTLE_ENDIAN).asIntBuffer().get(px, 0, count);
                GL15.glUnmapBuffer(GL21.GL_PIXEL_PACK_BUFFER);
            } finally {
                GL15.glBindBuffer(GL21.GL_PIXEL_PACK_BUFFER, 0);
            }

            return px;
        }
    }

    // Draws 2D things onto the phone's own picture instead of the window
    static final class Canvas {
        void draw(Consumer<Gfx> what, Runnable before, Runnable after) {
            Minecraft mc = Minecraft.getInstance();
            Window win = mc.getWindow();
            GuiGraphics g = new GuiGraphics(mc, mc.renderBuffers().bufferSource());
            g.flush();
            Matrix4fStack view = RenderSystem.getModelViewStack();
            RenderSystem.backupProjectionMatrix();
            view.pushMatrix();
            before.run();

            try {
                PhoneScreenTexture.target().bindWrite(true);
                RenderSystem.setProjectionMatrix(
                    new Matrix4f().setOrtho(0.0F, (float)(win.getWidth() / win.getGuiScale()), (float)(win.getHeight() / win.getGuiScale()), 0.0F, 1000.0F, 21000.0F),
                    VertexSorting.ORTHOGRAPHIC_Z
                );
                view.translation(0.0F, 0.0F, -11000.0F);
                RenderSystem.applyModelViewMatrix();
                Lighting.setupFor3DItems();
                GfxImpl.draw(g, what);
            } finally {
                after.run();
                RenderSystem.disableScissor();
                view.popMatrix();
                RenderSystem.applyModelViewMatrix();
                RenderSystem.restoreProjectionMatrix();
                mc.getMainRenderTarget().bindWrite(true);
            }
        }
    }
}
