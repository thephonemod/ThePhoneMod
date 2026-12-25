package dev.phonelink.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.vertex.PoseStack;
import dev.phonelink.ThirdPersonPhone;
import dev.phonelink.compat.Compat;
import dev.phonelink.compat.HeldPhone;
import dev.phonelink.compat.PhoneScreenTexture;
import dev.phonelink.net.PhoneLooks;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.layers.ItemInHandLayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(ItemInHandLayer.class)
abstract class PlayerPhoneLayerMixin {
    @ModifyExpressionValue(
        method = "render(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;ILnet/minecraft/world/entity/LivingEntity;FFFFFF)V",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/LivingEntity;getOffhandItem()Lnet/minecraft/world/item/ItemStack;")
    )
    private ItemStack phonelink$offhand(ItemStack real, @Local(argsOnly = true) LivingEntity who) {
        return HeldPhone.look(who) != null ? Compat.phoneStack() : real;
    }

    @WrapOperation(
        method = "renderArmWithItem",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/ItemInHandRenderer;renderItem(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/item/ItemDisplayContext;ZLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V"
        )
    )
    private void phonelink$phone(
        ItemInHandRenderer items,
        LivingEntity who,
        ItemStack stack,
        ItemDisplayContext where,
        boolean left,
        PoseStack pose,
        MultiBufferSource to,
        int light,
        Operation<Void> original
    ) {
        PhoneLooks.Look look = stack == Compat.phoneStack() ? HeldPhone.look(who) : null;
        if (look != null) {
            pose.pushPose();
            pose.mulPose(ThirdPersonPhone.inHand(left));
            PhoneScreenTexture.drawLook(pose, to, light, look);
            pose.popPose();
        } else {
            original.call(items, who, stack, where, left, pose, to, light);
        }
    }
}
