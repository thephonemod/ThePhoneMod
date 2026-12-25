package dev.thephonemod.compat;

import dev.thephonemod.ui.Gfx;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;

final class GfxImpl implements Gfx {
    private final GuiGraphicsExtractor g;

    GfxImpl(GuiGraphicsExtractor g) {
        this.g = g;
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
        this.g.fill(x1, y1, x2, y2, argb);
    }

    @Override
    public void text(String s, int x, int y, int argb) {
        this.g.text(PhoneFonts.get(), s, x, y, argb, PhoneFonts.shadow());
    }

    @Override
    public void textScaled(String s, float x, float y, float scale, int argb) {
        this.g.pose().pushMatrix();
        this.g.pose().translate(x, y);
        this.g.pose().scale(scale, scale);
        this.g.text(PhoneFonts.get(), s, 0, 0, argb, PhoneFonts.shadow());
        this.g.pose().popMatrix();
    }

    @Override
    public void image(Object texId, int x, int y, int w, int h, int u, int v, int rw, int rh, int texW, int texH) {
        Identifier tex = (Identifier)texId;
        this.g.pose().pushMatrix();
        this.g.pose().translate(x, y);
        this.g.pose().scale((float)w / rw, (float)h / rh);
        this.g.blit(RenderPipelines.GUI_TEXTURED, tex, 0, 0, u, v, rw, rh, texW, texH);
        this.g.pose().popMatrix();
    }

    @Override
    public void stamp(Object texId, float x, float y, float w, float h, int u, int v, int rw, int rh, int texW, int texH, int argb) {
        this.g.pose().pushMatrix();
        this.g.pose().translate(x, y);
        this.g.pose().scale(w / rw, h / rh);
        this.g.blit(RenderPipelines.GUI_TEXTURED, (Identifier)texId, 0, 0, u, v, rw, rh, rw, rh, texW, texH, argb);
        this.g.pose().popMatrix();
    }

    @Override
    public void pushTurned(float x, float y) {
        this.g.pose().pushMatrix();
        this.g.pose().translate(x, y);
        this.g.pose().rotate((float) (Math.PI / 2));
    }

    @Override
    public void push(float x, float y, float scale) {
        this.g.pose().pushMatrix();
        this.g.pose().translate(x, y);
        this.g.pose().scale(scale, scale);
    }

    @Override
    public void pop() {
        this.g.pose().popMatrix();
    }

    @Override
    public void scissor(int x1, int y1, int x2, int y2) {
        this.g.enableScissor(x1, y1, x2, y2);
    }

    @Override
    public void endScissor() {
        this.g.disableScissor();
    }

    @Override
    public void item(Object stack, int x, int y) {
        ItemStack st = (ItemStack)stack;
        this.g.item(st, x, y);
        this.g.itemDecorations(Minecraft.getInstance().font, st, x, y);
    }
}
