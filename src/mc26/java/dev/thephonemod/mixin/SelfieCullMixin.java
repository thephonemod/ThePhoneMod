package dev.thephonemod.mixin;

import dev.thephonemod.media.Capture;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LevelRenderer.class)
public abstract class SelfieCullMixin {
    @Inject(method = "repositionCamera", at = @At("HEAD"), cancellable = true)
    private void thephonemod$keepGrid(CameraRenderState camera, CallbackInfo ci) {
        if (Capture.selfiePass) {
            ci.cancel();
        }
    }
}
