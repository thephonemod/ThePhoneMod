package dev.thephonemod.mixin;

import dev.thephonemod.ThirdPersonPhone;
import dev.thephonemod.compat.HeldPhone;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(PlayerModel.class)
abstract class PlayerPhoneArmMixin {
    @Inject(method = "setupAnim(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V", at = @At("TAIL"))
    private void thephonemod$raiseArm(LivingEntity who, float walk, float speed, float age, float yaw, float pitch, CallbackInfo ci) {
        if (HeldPhone.look(who) != null) {
            PlayerModel<?> model = (PlayerModel<?>)(Object)this;
            boolean left = who.getMainArm() == HumanoidArm.RIGHT;
            float[] r = ThirdPersonPhone.armRotation(model.head.xRot, model.head.yRot, left, model.crouching);
            ModelPart arm = left ? model.leftArm : model.rightArm;
            arm.xRot = r[0];
            arm.yRot = r[1];
            arm.zRot = r[2];
            (left ? model.leftSleeve : model.rightSleeve).copyFrom(arm);
        }
    }
}
