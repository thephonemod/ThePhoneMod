package dev.thephonemod.mixin;

import dev.thephonemod.ThirdPersonPhone;
import dev.thephonemod.compat.HeldPhone;
import net.minecraft.client.model.HumanoidModel.ArmPose;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.world.entity.HumanoidArm;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(PlayerRenderer.class)
abstract class PlayerPhoneMixin {
    @Inject(method = "setModelProperties", at = @At("TAIL"))
    private void thephonemod$phoneOut(AbstractClientPlayer player, CallbackInfo ci) {
        if (HeldPhone.look(player) != null) {
            PlayerModel<?> model = (PlayerModel<?>)((LivingEntityRenderer<?, ?>)(Object)this).getModel();
            if (player.getMainArm() == HumanoidArm.RIGHT) {
                model.leftArmPose = ArmPose.ITEM;
            } else {
                model.rightArmPose = ArmPose.ITEM;
            }

            ThirdPersonPhone.seen(player.getUUID());
        }
    }
}
