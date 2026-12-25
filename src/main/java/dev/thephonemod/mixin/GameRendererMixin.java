package dev.thephonemod.mixin;

import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.vertex.PoseStack;
import dev.thephonemod.HandPhone;
import dev.thephonemod.compat.Compat;
import dev.thephonemod.media.Capture;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GameRenderer.class)
public abstract class GameRendererMixin {
    @Inject(method = "render", at = @At("HEAD"))
    private void thephonemod$screenInHand(CallbackInfo ci) {
        Compat.drawWaitingScreen();
    }

    @Inject(method = "render", at = @At("RETURN"))
    private void thephonemod$screenDrawn(CallbackInfo ci) {
        Capture.onScreenDrawn();
    }

    @Inject(method = "renderItemInHand", at = @At("HEAD"))
    private void thephonemod$handsStart(CallbackInfo ci) {
        HandPhone.handPass(true);
    }

    @Inject(method = "renderItemInHand", at = @At("RETURN"))
    private void thephonemod$handsEnd(CallbackInfo ci) {
        HandPhone.handPass(false);
    }

    @Inject(method = "bobView", at = @At("HEAD"))
    private void thephonemod$bobStart(CallbackInfo ci, @Local(argsOnly = true) PoseStack pose) {
        HandPhone.bobBefore(pose.last().pose());
    }

    @Inject(method = "bobView", at = @At("RETURN"))
    private void thephonemod$bobEnd(CallbackInfo ci, @Local(argsOnly = true) PoseStack pose) {
        HandPhone.bobAfter(pose.last().pose());
    }
}
