package dev.thephonemod.mixin;

import dev.thephonemod.HandPhone;
import net.minecraft.client.gui.Hud;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Hud.class)
abstract class VignetteMixin {
    @Inject(method = "extractVignette", at = @At("HEAD"), cancellable = true)
    private void thephonemod$noVignette(CallbackInfo ci) {
        if (HandPhone.noVignette()) {
            ci.cancel();
        }
    }
}
