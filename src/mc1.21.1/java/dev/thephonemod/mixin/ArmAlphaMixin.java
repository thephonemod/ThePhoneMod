package dev.thephonemod.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.thephonemod.HandPhone;
import dev.thephonemod.compat.HeldPhone;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(PlayerRenderer.class)
abstract class ArmAlphaMixin {
    @Inject(method = "renderHand", at = @At("HEAD"))
    private void thephonemod$start(CallbackInfo ci) {
        HeldPhone.firstPerson = true;
    }

    @Inject(method = "renderHand", at = @At("RETURN"))
    private void thephonemod$end(CallbackInfo ci) {
        HeldPhone.firstPerson = false;
    }

    @WrapOperation(
        method = "renderHand",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/RenderType;entitySolid(Lnet/minecraft/resources/ResourceLocation;)Lnet/minecraft/client/renderer/RenderType;"
        )
    )
    private RenderType thephonemod$seeThrough(ResourceLocation skin, Operation<RenderType> orig) {
        return HandPhone.fadeArm() ? RenderType.entityTranslucent(skin) : orig.call(skin);
    }

    @WrapOperation(
        method = "renderHand",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/client/model/geom/ModelPart;render(Lcom/mojang/blaze3d/vertex/PoseStack;Lcom/mojang/blaze3d/vertex/VertexConsumer;II)V"
        )
    )
    private void thephonemod$armAlpha(ModelPart part, PoseStack pose, VertexConsumer to, int light, int overlay, Operation<Void> orig) {
        if (HandPhone.fadeArm()) {
            part.render(pose, to, light, overlay, HandPhone.armColor());
        } else {
            orig.call(part, pose, to, light, overlay);
        }
    }
}
