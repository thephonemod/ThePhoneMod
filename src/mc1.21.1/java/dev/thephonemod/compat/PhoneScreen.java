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
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        this.renderBackground(g, mouseX, mouseY, partialTick);
        GfxImpl.draw(g, out -> ThePhoneMod.ui().render(out, mouseX, mouseY));
    }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        if (Minecraft.getInstance().level == null) {
            super.renderBackground(g, mouseX, mouseY, partialTick);
        }
    }

    @Override
    public void onFilesDrop(List<Path> files) {
        ThePhoneMod.ui().onFilesDropped(files);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public boolean mouseReleased(double x, double y, int button) {
        return ThePhoneMod.ui().mouseReleased(x, y, button) || super.mouseReleased(x, y, button);
    }

    @Override
    public boolean mouseDragged(double x, double y, int button, double dx, double dy) {
        return ThePhoneMod.ui().mouseDragged(x, y, button) || super.mouseDragged(x, y, button, dx, dy);
    }

    @Override
    public boolean mouseClicked(double x, double y, int button) {
        return ThePhoneMod.ui().mouseClicked(x, y, button) || super.mouseClicked(x, y, button);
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

    // Emoji arrive in two halves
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
