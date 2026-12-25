package dev.thephonemod.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.thephonemod.media.Capture;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(Minecraft.class)
public abstract class CameraNamesMixin {
    @ModifyReturnValue(method = "renderNames", at = @At("RETURN"))
    private static boolean thephonemod$noNames(boolean names) {
        return names && !Capture.selfiePass;
    }
}
