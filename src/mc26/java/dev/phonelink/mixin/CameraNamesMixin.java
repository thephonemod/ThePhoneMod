package dev.phonelink.mixin;

import dev.phonelink.media.Capture;
import net.minecraft.client.renderer.entity.ItemFrameRenderer;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin({LivingEntityRenderer.class, ItemFrameRenderer.class})
public abstract class CameraNamesMixin {
    @Inject(method = "shouldShowName(Lnet/minecraft/world/entity/Entity;D)Z", at = @At("HEAD"), cancellable = true)
    private void phonelink$noNames(Entity entity, double distance, CallbackInfoReturnable<Boolean> cir) {
        if (Capture.selfiePass) {
            cir.setReturnValue(false);
        }
    }
}
