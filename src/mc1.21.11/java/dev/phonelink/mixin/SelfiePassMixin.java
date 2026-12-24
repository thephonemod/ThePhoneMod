package dev.phonelink.mixin;

import dev.phonelink.PhoneLink;
import dev.phonelink.media.Capture;
import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.TextureFilteringMethod;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.GlobalSettingsUniform;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GameRenderer.class)
public abstract class SelfiePassMixin {
    @Shadow
    @Final
    private Minecraft minecraft;
    @Shadow
    @Final
    private Camera mainCamera;
    @Shadow
    @Final
    private GlobalSettingsUniform globalSettingsUniform;

    @Shadow
    public abstract void updateCamera(DeltaTracker delta);

    @Shadow
    public abstract void renderLevel(DeltaTracker delta);

    @Inject(method = "render", at = @At("HEAD"))
    private void phonelink$selfiePass(DeltaTracker deltaTracker, boolean renderLevel, CallbackInfo ci) {
        if (renderLevel && !this.minecraft.noRender && this.minecraft.isGameLoadFinished() && this.minecraft.level != null && Capture.wantSelfieFrame()) {
            Capture.beginSelfiePass();

            try {
                this.updateCamera(deltaTracker);
                this.phonelink$place(deltaTracker);
                this.renderLevel(deltaTracker);
                Capture.onSelfieRendered();
            } catch (RuntimeException e) {
                PhoneLink.LOG.warn("The Phone Mod: a camera picture failed", e);
            } finally {
                Capture.endSelfiePass();
            }
        }
    }

    // The camera position is only uploaded once per frame
    @Unique
    private void phonelink$place(DeltaTracker deltaTracker) {
        this.globalSettingsUniform.update(
            this.minecraft.getWindow().getWidth(),
            this.minecraft.getWindow().getHeight(),
            this.minecraft.options.glintStrength().get(),
            this.minecraft.level.getGameTime(),
            deltaTracker,
            this.minecraft.options.getMenuBackgroundBlurriness(),
            this.mainCamera,
            this.minecraft.options.textureFiltering().get() == TextureFilteringMethod.RGSS
        );
    }
}
