package dev.thephonemoddev.mixin;

import dev.thephonemoddev.HudCount;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Gui.class)
public abstract class HudWatch {
    @Inject(method = "extractRenderState(Lnet/minecraft/client/DeltaTracker;ZZ)V", at = @At("HEAD"))
    private void watch(DeltaTracker t, boolean level, boolean loaded, CallbackInfo ci) {
        HudCount.asked++;
        if (Minecraft.getInstance().gui.hud.isHidden()) HudCount.off++;
    }
}
