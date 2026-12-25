package dev.thephonemod.mixin;

import dev.thephonemod.media.Capture;
import dev.thephonemod.media.RenderQuirks;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// Close enough to the player to reuse the visible chunks
@Mixin(LevelRenderer.class)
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

    @Inject(method = "cullTerrain", at = @At("HEAD"), cancellable = true)
    private void thephonemod$keepChunks(Camera camera, Frustum frustum, boolean spectator, CallbackInfo ci) {
        if (Capture.selfiePass && !RenderQuirks.ownChunkRenderer()) {
            ci.cancel();
            this.applyFrustum(offsetFrustum(frustum));
            // what your own eyes see has to be picked again afterwards
            this.prevCamRotX = Double.NaN;
        }
    }

    @Inject(method = "scheduleTranslucentSectionResort", at = @At("HEAD"), cancellable = true)
    private void thephonemod$keepSorted(Vec3 camera, CallbackInfo ci) {
        if (Capture.selfiePass) {
            ci.cancel();
        }
    }
}
