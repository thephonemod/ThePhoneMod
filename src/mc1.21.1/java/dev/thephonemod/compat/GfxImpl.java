package dev.thephonemod.compat;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.math.Axis;
import dev.thephonemod.ui.Gfx;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import org.joml.Matrix4f;
import org.lwjgl.opengl.GL11;

// Boxes and text are collected and only drawn when something else comes along
final class GfxImpl implements Gfx {
    private static final int FULL = 15728880;
    private final GuiGraphics g;

    private GfxImpl(GuiGraphics g) {
        this.g = g;
    }

    static void draw(GuiGraphics g, Consumer<Gfx> what) {
        g.flush();
        what.accept(new GfxImpl(g));
        g.flush();
    }

    // Items in the hotbar would otherwise stick out through the phone
    static void onTop(GuiGraphics g, Consumer<Gfx> what) {
        g.flush();
        clearDepth();
        draw(g, what);
    }

    private static void clearDepth() {
        RenderSystem.clear(GL11.GL_DEPTH_BUFFER_BIT, Minecraft.ON_OSX);
    }

    @Override
    public int width() {
        return Minecraft.getInstance().getWindow().getGuiScaledWidth();
    }

    @Override
    public int height() {
        return Minecraft.getInstance().getWindow().getGuiScaledHeight();
    }

    @Override
    public void fill(int x1, int y1, int x2, int y2, int argb) {
        int left = Math.min(x1, x2);
        int right = Math.max(x1, x2);
        int top = Math.min(y1, y2);
        int bottom = Math.max(y1, y2);
        Matrix4f m = this.g.pose().last().pose();
        VertexConsumer v = this.g.bufferSource().getBuffer(RenderType.gui());
        v.addVertex(m, left, top, 0.0F).setColor(argb);
        v.addVertex(m, left, bottom, 0.0F).setColor(argb);
        v.addVertex(m, right, bottom, 0.0F).setColor(argb);
        v.addVertex(m, right, top, 0.0F).setColor(argb);
    }

    @Override
    public void text(String s, int x, int y, int argb) {
        // The font turns nearly invisible colors into solid ones
        if (s == null || argb >>> 24 < 4) {
            return;
        }

        Font f = PhoneFonts.get();
        if (PhoneFonts.shadow()) {
            this.letters(f, s, x + 1, y + 1, argb & 0xFF000000 | argb >> 2 & 0x3F3F3F);
        }

        this.letters(f, s, x, y, argb);
    }

    private void letters(Font f, String s, int x, int y, int argb) {
        f.drawInBatch(s, x, y, argb, false, this.g.pose().last().pose(), this.g.bufferSource(), Font.DisplayMode.NORMAL, 0, FULL, f.isBidirectional());
    }

    @Override
    public void textScaled(String s, float x, float y, float scale, int argb) {
        this.push(x, y, scale);
        this.text(s, 0, 0, argb);
        this.pop();
    }

    @Override
    public void image(Object texId, int x, int y, int w, int h, int u, int v, int rw, int rh, int texW, int texH) {
        this.stamp(texId, x, y, w, h, u, v, rw, rh, texW, texH, -1);
    }

    @Override
    public void stamp(Object texId, float x, float y, float w, float h, int u, int v, int rw, int rh, int texW, int texH, int argb) {
        this.g.flush();
        RenderSystem.setShaderTexture(0, (ResourceLocation)texId);
        RenderSystem.setShader(GameRenderer::getPositionTexColorShader);
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        float u1 = (float)u / texW;
        float v1 = (float)v / texH;
        float u2 = (float)(u + rw) / texW;
        float v2 = (float)(v + rh) / texH;
        Matrix4f m = this.g.pose().last().pose();
        BufferBuilder b = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
        b.addVertex(m, x, y, 0.0F).setUv(u1, v1).setColor(argb);
        b.addVertex(m, x, y + h, 0.0F).setUv(u1, v2).setColor(argb);
        b.addVertex(m, x + w, y + h, 0.0F).setUv(u2, v2).setColor(argb);
        b.addVertex(m, x + w, y, 0.0F).setUv(u2, v1).setColor(argb);
        BufferUploader.drawWithShader(b.buildOrThrow());
        RenderSystem.disableBlend();
    }

    @Override
    public void pushTurned(float x, float y) {
        this.g.pose().pushPose();
        this.g.pose().translate(x, y, 0.0F);
        this.g.pose().mulPose(Axis.ZP.rotationDegrees(90.0F));
    }

    @Override
    public void push(float x, float y, float scale) {
        this.g.pose().pushPose();
        this.g.pose().translate(x, y, 0.0F);
        this.g.pose().scale(scale, scale, 1.0F);
    }

    @Override
    public void pop() {
        this.g.pose().popPose();
    }

    @Override
    public void scissor(int x1, int y1, int x2, int y2) {
        this.g.flush();
        this.g.enableScissor(x1, y1, x2, y2);
    }

    @Override
    public void endScissor() {
        this.g.flush();
        this.g.disableScissor();
    }

    @Override
    public void item(Object stack, int x, int y) {
        ItemStack st = (ItemStack)stack;
        this.g.flush();
        this.g.renderItem(st, x, y);
        this.g.renderItemDecorations(Minecraft.getInstance().font, st, x, y);
        this.g.flush();
        clearDepth();
    }
}
