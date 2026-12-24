package dev.phonelink.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.phonelink.media.Capture;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(Minecraft.class)
public abstract class CameraNamesMixin {
    @ModifyReturnValue(method = "renderNames", at = @At("RETURN"))
    private static boolean phonelink$noNames(boolean names) {
        return names && !Capture.selfiePass;
    }
}
