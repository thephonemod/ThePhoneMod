package dev.thephonemod.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.thephonemod.compat.HandDraw;
import net.minecraft.client.renderer.FirstPersonHandsAndItemsRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.state.level.FirstPersonHandsAndItemsRenderState;
import net.minecraft.client.renderer.state.level.PlayerRenderState;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// Priority: has to run before mods that cancel hand rendering, e.g. Punchy
@Mixin(value = FirstPersonHandsAndItemsRenderer.class, priority = 500)
abstract class HandPhoneRenderMixin {
    @Shadow
    private void renderPlayerArm(PoseStack pose, SubmitNodeCollector buffers, int light, float equip, float swing, HumanoidArm arm, PlayerRenderState player) {
    }

    @Inject(method = "submitArmWithItem", at = @At("HEAD"), cancellable = true)
    private void thephonemod$phoneInHand(
        PlayerRenderState player,
        FirstPersonHandsAndItemsRenderState state,
        float partialTick,
        float pitch,
        InteractionHand hand,
        float swing,
        ItemStack stack,
        float equip,
        PoseStack pose,
        SubmitNodeCollector buffers,
        int light,
        CallbackInfo ci
    ) {
        if (HandDraw.draw(hand, stack, pose, buffers, light, side -> this.renderPlayerArm(pose, buffers, light, 0.0F, 0.0F, side, player))) {
            ci.cancel();
        }
    }
}
