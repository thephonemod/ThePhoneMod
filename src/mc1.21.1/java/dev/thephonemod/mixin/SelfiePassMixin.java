package dev.thephonemod.mixin;

import dev.thephonemod.ThePhoneMod;
import dev.thephonemod.media.Capture;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GameRenderer.class)
public abstract class SelfiePassMixin {
    @Shadow
    @Final
    Minecraft minecraft;

    @Shadow
    public abstract void renderLevel(DeltaTracker delta);

    @Inject(method = "render", at = @At("HEAD"))
    private void thephonemod$selfiePass(DeltaTracker deltaTracker, boolean renderLevel, CallbackInfo ci) {
        if (renderLevel && !this.minecraft.noRender && this.minecraft.isGameLoadFinished() && this.minecraft.level != null && Capture.wantSelfieFrame()) {
            Capture.beginSelfiePass();

            try {
                this.renderLevel(deltaTracker);
                Capture.onSelfieRendered();
            } catch (RuntimeException e) {
                ThePhoneMod.LOG.warn("The Phone Mod: a camera picture failed", e);
            } finally {
                Capture.endSelfiePass();
                this.minecraft.getMainRenderTarget().bindWrite(true);
            }
        }
    }
}
