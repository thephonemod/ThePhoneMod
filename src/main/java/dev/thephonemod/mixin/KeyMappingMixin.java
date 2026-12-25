package dev.thephonemod.mixin;

import com.mojang.blaze3d.platform.InputConstants;
import dev.thephonemod.Keys;
import net.minecraft.client.KeyMapping;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(KeyMapping.class)
public abstract class KeyMappingMixin {
    @Inject(method = "click", at = @At("TAIL"))
    private static void thephonemod$sharedKey(InputConstants.Key key, CallbackInfo ci) {
        Keys.pressed(key);
    }
}
