package dev.thephonemod.compat;

import dev.thephonemod.ThePhoneMod;
import java.nio.file.Path;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

final class PhoneScreen extends Screen {
    final Screen parent;
    private char half;

    PhoneScreen(Screen parent) {
        super(Component.literal("Phone"));
        this.parent = parent;
    }

    @Override
    public void onClose() {
        Compat.closeScreen();
    }

    @Override
    protected void init() {
        ThePhoneMod.ui().onOpened();
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        this.renderBackground(g, mx, my, pt);
        GfxImpl.draw(g, out -> ThePhoneMod.ui().render(out, mx, my));
    }

    @Override
    public void renderBackground(GuiGraphics g, int mx, int my, float pt) {
        if (Minecraft.getInstance().level == null) {
            super.renderBackground(g, mx, my, pt);
        }
    }

    @Override
    public void onFilesDrop(List<Path> fileList) {
        ThePhoneMod.ui().onFilesDropped(fileList);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public boolean mouseReleased(double x, double y, int btn) {
        return ThePhoneMod.ui().mouseReleased(x, y, btn) || super.mouseReleased(x, y, btn);
    }

    @Override
    public boolean mouseDragged(double x, double y, int button, double dx, double dy) {
        return ThePhoneMod.ui().mouseDragged(x, y, button) || super.mouseDragged(x, y, button, dx, dy);
    }

    @Override
    public boolean mouseClicked(double x, double y, int btn) {
        return ThePhoneMod.ui().mouseClicked(x, y, btn) || super.mouseClicked(x, y, btn);
    }

    @Override
    public boolean mouseScrolled(double x, double y, double scrollX, double scrollY) {
        return ThePhoneMod.ui().mouseScrolled(scrollX, scrollY);
    }

    @Override
    public boolean keyPressed(int key, int scancode, int mods) {
        int k = Glfw.scancode(key);
        if (ThePhoneMod.ui().passMovement(k, scancode, true)) {
            return true;
        }

        return ThePhoneMod.ui().keyPressed(k, scancode, Glfw.mods(mods)) || super.keyPressed(key, scancode, mods);
    }

    @Override
    public boolean keyReleased(int key, int scancode, int mods) {
        ThePhoneMod.ui().passMovement(Glfw.scancode(key), scancode, false);
        return super.keyReleased(key, scancode, mods);
    }

    @Override
    public boolean charTyped(char c, int mods) {
        if (Character.isHighSurrogate(c)) {
            this.half = c;
            return true;
        }

        String s = Character.isLowSurrogate(c) && this.half != 0 ? "" + this.half + c : String.valueOf(c);
        this.half = 0;
        return ThePhoneMod.ui().charTyped(s);
    }

    @Override
    public void removed() {
        ThePhoneMod.ui().onClosed();
    }
}
