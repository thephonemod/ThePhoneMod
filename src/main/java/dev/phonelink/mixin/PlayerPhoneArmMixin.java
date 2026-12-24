package dev.phonelink.mixin;

import dev.phonelink.ThirdPersonPhone;
import dev.phonelink.compat.PhoneLookHolder;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.world.entity.HumanoidArm;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(PlayerModel.class)
abstract class PlayerPhoneArmMixin {
    @Inject(method = "setupAnim(Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;)V", at = @At("TAIL"))
    private void phonelink$raiseArm(AvatarRenderState state, CallbackInfo ci) {
        PhoneLookHolder h = (PhoneLookHolder)state;
        if (h.phonelink$look() != null) {
            HumanoidModel<?> model = (HumanoidModel<?>)(Object)this;
            boolean left = h.phonelink$side() == HumanoidArm.LEFT;
            float[] r = ThirdPersonPhone.armRotation(model.head.xRot, model.head.yRot, left, state.isCrouching);
            ModelPart arm = left ? model.leftArm : model.rightArm;
            arm.xRot = r[0];
            arm.yRot = r[1];
            arm.zRot = r[2];
        }
    }
}
