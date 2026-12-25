package dev.thephonemod.mixin;

import dev.thephonemod.media.Capture;
import net.minecraft.client.Camera;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Camera.class)
public abstract class SelfieFovMixin {
    @Inject(method = "calculateFov", at = @At("RETURN"), cancellable = true)
    private void thephonemod$selfieFov(float partialTicks, CallbackInfoReturnable<Float> cir) {
        if (Capture.selfiePass) {
            cir.setReturnValue(Capture.fov((Float)cir.getReturnValue()));
        }
    }
}
