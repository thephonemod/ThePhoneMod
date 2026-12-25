package dev.thephonemod.compat;

import dev.thephonemod.ThePhoneMod;
import java.nio.file.Path;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

final class PhoneScreen extends Screen {
    private boolean textInputOn;
    final Screen parent;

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
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        this.syncTextInput();
        ThePhoneMod.ui().render(new GfxImpl(g), mouseX, mouseY);
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        if (Minecraft.getInstance().level == null) {
            super.extractBackground(g, mouseX, mouseY, partialTick);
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
    public boolean mouseReleased(MouseButtonEvent event) {
        return ThePhoneMod.ui().mouseReleased(event.x(), event.y(), Input.button(event.button())) || super.mouseReleased(event);
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        return ThePhoneMod.ui().mouseDragged(event.x(), event.y(), Input.button(event.button())) || super.mouseDragged(event, dx, dy);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        boolean handled = ThePhoneMod.ui().mouseClicked(event.x(), event.y(), Input.button(event.button())) || super.mouseClicked(event, doubleClick);
        this.syncTextInput();
        return handled;
    }

    @Override
    public boolean mouseScrolled(double x, double y, double scrollX, double scrollY) {
        return ThePhoneMod.ui().mouseScrolled(scrollX, scrollY);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (ThePhoneMod.ui().passMovement(Input.key(event), Input.code(event), true)) {
            return true;
        }

        boolean handled = ThePhoneMod.ui().keyPressed(Input.key(event), Input.code(event), Input.mods(event)) || super.keyPressed(event);
        this.syncTextInput();
        return handled;
    }

    @Override
    public boolean keyReleased(KeyEvent event) {
        ThePhoneMod.ui().passMovement(Input.key(event), Input.code(event), false);
        return super.keyReleased(event);
    }

    @Override
    public boolean charTyped(CharacterEvent event) {
        return ThePhoneMod.ui().charTyped(event.codepointAsString());
    }

    void syncTextInput() {
        boolean want = ThePhoneMod.ui().isTyping();
        if (want != this.textInputOn) {
            this.textInputOn = want;
            Minecraft.getInstance().onTextInputFocusChange(this, want);
        }
    }

    @Override
    public void removed() {
        if (this.textInputOn) {
            this.textInputOn = false;
            Minecraft.getInstance().onTextInputFocusChange(this, false);
        }

        ThePhoneMod.ui().onClosed();
    }
}
