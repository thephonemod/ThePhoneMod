package dev.thephonemoddev.mixin;

import dev.thephonemoddev.HudCount;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Minecraft.class)
public abstract class FrameWatch {
    @Inject(method = "runTick", at = @At("HEAD"))
    private void frame(boolean b, CallbackInfo ci) {
        HudCount.frames++;
    }
}
