package dev.thephonemod.mixin;

import dev.thephonemod.media.Capture;
import dev.thephonemod.media.RenderQuirks;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.culling.Frustum;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = LevelRenderer.class, priority = 1100)
public abstract class SelfieCullMixin {
    @Shadow
    private double prevCamRotX;

    @Shadow
    private void applyFrustum(Frustum frustum) {
    }

    @Shadow
    public static Frustum offsetFrustum(Frustum frustum) {
        throw new AssertionError();
    }

    @Inject(method = "setupRender", at = @At("HEAD"), cancellable = true)
    private void thephonemod$keepChunks(Camera cam, Frustum frustum, boolean captured, boolean spectator, CallbackInfo ci) {
        if (Capture.selfiePass && !RenderQuirks.ownChunkRenderer()) {
            ci.cancel();
            this.applyFrustum(offsetFrustum(frustum));
            this.prevCamRotX = Double.NaN;
        }
    }

    @ModifyConstant(method = "renderSectionLayer", constant = @Constant(doubleValue = 1.0), require = 0)
    private double thephonemod$keepSorted(double far) {
        return Capture.selfiePass ? Double.MAX_VALUE : far;
    }
}
