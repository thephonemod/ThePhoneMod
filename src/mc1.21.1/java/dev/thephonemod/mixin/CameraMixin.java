package dev.thephonemod.mixin;

import dev.thephonemod.media.Capture;
import net.minecraft.client.Camera;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.BlockGetter;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Camera.class)
public abstract class CameraMixin {
    @Shadow
    private boolean detached;
    @Shadow
    private Entity entity;

    @Shadow
    protected abstract void setRotation(float yaw, float pitch);

    @Shadow
    protected abstract void setPosition(double x, double y, double z);

    @Inject(method = "setup", at = @At("TAIL"))
    private void thephonemod$selfie(BlockGetter level, Entity watching, boolean outside, boolean mirrored, float partialTick, CallbackInfo ci) {
        if (Capture.debugCamera != null && this.entity != null && !Capture.selfiePass) {
            double[] c = Capture.debugCameraPose(this.entity, partialTick);
            this.setRotation((float)c[3], (float)c[4]);
            this.setPosition(c[0], c[1], c[2]);
            this.detached = true;
        } else if (Capture.frontPass && this.entity != null) {
            double[] pose = Capture.selfiePose(this.entity, partialTick);
            this.setRotation((float)pose[3], (float)pose[4]);
            this.setPosition(pose[0], pose[1], pose[2]);
            this.detached = true;
        }
    }
}
