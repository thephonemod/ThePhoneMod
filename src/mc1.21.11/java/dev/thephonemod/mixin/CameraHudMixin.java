package dev.thephonemod.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import dev.thephonemod.media.Capture;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

// Don't toggle the HUD here, other mods and clients watch that flag
@Mixin(GameRenderer.class)
public abstract class CameraHudMixin {
    @ModifyExpressionValue(
        method = {"renderItemInHand", "renderLevel"},
        at = @At(value = "FIELD", target = "Lnet/minecraft/client/Options;hideGui:Z")
    )
    private boolean thephonemod$worldOnly(boolean hidden) {
        return hidden || Capture.selfiePass;
    }
}
