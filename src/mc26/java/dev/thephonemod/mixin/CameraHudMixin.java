package dev.thephonemod.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.thephonemod.media.Capture;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.state.GameRenderState;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

// Going through the HUD for this made it flash with some mods and clients
@Mixin(GameRenderer.class)
public abstract class CameraHudMixin {
    @Shadow
    @Final
    private GameRenderState gameRenderState;

    @WrapOperation(
        method = "extract",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/Gui;extractRenderState(Lnet/minecraft/client/DeltaTracker;ZZ)V")
    )
    private void thephonemod$worldOnly(Gui gui, DeltaTracker time, boolean level, boolean loaded, Operation<Void> original) {
        if (Capture.selfiePass) {
            this.gameRenderState.guiRenderState.isHudHidden = true;
        } else {
            original.call(gui, time, level, loaded);
        }
    }
}
