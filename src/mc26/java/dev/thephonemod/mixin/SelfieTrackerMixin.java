package dev.thephonemod.mixin;

import dev.thephonemod.media.Capture;
import net.minecraft.client.SectionUpdateTracker;
import net.minecraft.core.SectionPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(SectionUpdateTracker.class)
public abstract class SelfieTrackerMixin {
    @Inject(method = "repositionCamera", at = @At("HEAD"), cancellable = true)
    private void thephonemod$keepCentre(SectionPos pos, CallbackInfo ci) {
        if (Capture.selfiePass) {
            ci.cancel();
        }
    }
}
