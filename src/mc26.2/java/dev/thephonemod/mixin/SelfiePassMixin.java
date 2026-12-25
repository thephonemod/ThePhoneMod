package dev.thephonemod.mixin;

import dev.thephonemod.ThePhoneMod;
import dev.thephonemod.media.Capture;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.TextureFilteringMethod;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.GlobalSettingsUniform;
import net.minecraft.client.renderer.state.GameRenderState;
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
    private GameRenderState gameRenderState;
    @Shadow
    @Final
    private GlobalSettingsUniform globalSettingsUniform;
    @Shadow
    @Final
    private Minecraft minecraft;

    @Shadow
    public abstract void update(DeltaTracker delta);

    @Shadow
    public abstract void extract(DeltaTracker delta, boolean tick);

    @Shadow
    public abstract void renderLevel(DeltaTracker delta);

    @Inject(method = "extract", at = @At("HEAD"))
    private void thephonemod$selfiePass(DeltaTracker deltaTracker, boolean renderLevel, CallbackInfo ci) {
        if (renderLevel && Capture.wantSelfieFrame()) {
            Capture.beginSelfiePass();

            try {
                this.update(deltaTracker);
                this.extract(deltaTracker, true);
                this.thephonemod$place(deltaTracker);
                this.renderLevel(deltaTracker);
                Capture.onSelfieRendered();
            } catch (RuntimeException e) {
                ThePhoneMod.LOG.warn("The Phone Mod: a camera picture failed", e);
            } finally {
                Capture.endSelfiePass();
                this.update(deltaTracker);
            }
        }
    }

    // The camera position is only uploaded once per frame
    @Unique
    private void thephonemod$place(DeltaTracker deltaTracker) {
        GameRenderState s = this.gameRenderState;
        this.globalSettingsUniform.update(
            s.windowRenderState.width,
            s.windowRenderState.height,
            s.optionsRenderState.glintStrength,
            this.minecraft.level == null ? 0L : this.minecraft.level.getGameTime(),
            deltaTracker,
            s.optionsRenderState.menuBackgroundBlurriness,
            s.levelRenderState.cameraRenderState.pos,
            s.optionsRenderState.textureFiltering == TextureFilteringMethod.RGSS
        );
    }
}
