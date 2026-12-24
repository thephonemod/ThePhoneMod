package dev.phonelink.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.vertex.PoseStack;
import dev.phonelink.ThirdPersonPhone;
import dev.phonelink.compat.PhoneLookHolder;
import dev.phonelink.compat.PhoneScreenTexture;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.layers.ItemInHandLayer;
import net.minecraft.client.renderer.entity.state.ArmedEntityRenderState;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(ItemInHandLayer.class)
abstract class PlayerPhoneLayerMixin {
    @WrapOperation(
        method = "submitArmWithItem",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/item/ItemStackRenderState;submit(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;III)V"
        )
    )
    private void phonelink$phone(
        ItemStackRenderState item,
        PoseStack pose,
        SubmitNodeCollector collector,
        int light,
        int overlay,
        int outline,
        Operation<Void> original,
        ArmedEntityRenderState state,
        ItemStackRenderState itemArg,
        ItemStack stack,
        HumanoidArm arm
    ) {
        if (state instanceof PhoneLookHolder h && h.phonelink$look() != null && h.phonelink$side() == arm) {
            pose.pushPose();
            pose.mulPose(ThirdPersonPhone.inHand(arm == HumanoidArm.LEFT));
            PhoneScreenTexture.drawLook(pose, collector, light, h.phonelink$look());
            pose.popPose();
        } else {
            original.call(new Object[]{item, pose, collector, light, overlay, outline});
        }
    }
}
