package dev.phonelink.mixin;

import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.vertex.PoseStack;
import dev.phonelink.HandPhone;
import dev.phonelink.compat.Compat;
import dev.phonelink.media.Capture;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GameRenderer.class)
public abstract class GameRendererMixin {
    @Inject(method = "render", at = @At("HEAD"))
    private void phonelink$screenInHand(CallbackInfo ci) {
        Compat.drawWaitingScreen();
    }

    @Inject(method = "render", at = @At("RETURN"))
    private void phonelink$screenDrawn(CallbackInfo ci) {
        Capture.onScreenDrawn();
    }

    @Inject(method = "renderItemInHand", at = @At("HEAD"))
    private void phonelink$handsStart(CallbackInfo ci) {
        HandPhone.handPass(true);
    }

    @Inject(method = "renderItemInHand", at = @At("RETURN"))
    private void phonelink$handsEnd(CallbackInfo ci) {
        HandPhone.handPass(false);
    }

    @Inject(method = "bobView", at = @At("HEAD"))
    private void phonelink$bobStart(CallbackInfo ci, @Local(argsOnly = true) PoseStack pose) {
        HandPhone.bobBefore(pose.last().pose());
    }

    @Inject(method = "bobView", at = @At("RETURN"))
    private void phonelink$bobEnd(CallbackInfo ci, @Local(argsOnly = true) PoseStack pose) {
        HandPhone.bobAfter(pose.last().pose());
    }
}
