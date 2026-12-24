package dev.phonelink.mixin;

import dev.phonelink.HandPhone;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Minecraft.class)
abstract class PauseMixin {
    @Inject(method = "pauseGame", at = @At("HEAD"), cancellable = true)
    private void phonelink$escPutsPhoneAway(boolean pauseOnly, CallbackInfo ci) {
        if (HandPhone.onEscape()) {
            ci.cancel();
        }
    }
}
