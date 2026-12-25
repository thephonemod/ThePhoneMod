package dev.thephonemod.mixin;

import dev.thephonemod.media.Capture;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GameRenderer.class)
public abstract class WorldDrawnMixin {
    @Inject(method = "renderItemInHand", at = @At("HEAD"))
    private void thephonemod$worldDrawn(CallbackInfo ci) {
        Capture.onWorldDrawn();
    }
}
