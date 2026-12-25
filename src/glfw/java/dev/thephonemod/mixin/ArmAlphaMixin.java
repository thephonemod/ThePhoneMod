package dev.thephonemod.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.vertex.PoseStack;
import dev.thephonemod.HandPhone;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(AvatarRenderer.class)
abstract class ArmAlphaMixin {
    @WrapOperation(
        method = "renderHand",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/SubmitNodeCollector;submitModelPart(Lnet/minecraft/client/model/geom/ModelPart;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/rendertype/RenderType;IILnet/minecraft/client/renderer/texture/TextureAtlasSprite;)V"
        )
    )
    private void thephonemod$armAlpha(
        SubmitNodeCollector c, ModelPart part, PoseStack pose, RenderType type, int light, int overlay, TextureAtlasSprite sprite, Operation<Void> original
    ) {
        if (HandPhone.fadeArm()) {
            c.order(1000).submitModelPart(part, pose, type, light, overlay, sprite, HandPhone.armColor(), null);
        } else {
            original.call(new Object[]{c, part, pose, type, light, overlay, sprite});
        }
    }
}
