package dev.thephonemod.mixin;

import dev.thephonemod.media.Capture;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(GameRenderer.class)
public abstract class SelfieFovMixin {
    @Inject(method = "getFov", at = @At("RETURN"), cancellable = true)
    private void thephonemod$selfieFov(Camera camera, float partialTicks, boolean world, CallbackInfoReturnable<Double> cir) {
        if (Capture.selfiePass && world) {
            cir.setReturnValue((double)Capture.fov(cir.getReturnValue().floatValue()));
        }
    }
}
