package dev.thephonemod.mixin;

import dev.thephonemod.ThirdPersonPhone;
import dev.thephonemod.compat.Compat;
import dev.thephonemod.compat.PhoneLookHolder;
import dev.thephonemod.net.PhoneLooks;
import net.minecraft.client.model.HumanoidModel.ArmPose;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.world.entity.Avatar;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemDisplayContext;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(AvatarRenderer.class)
abstract class PlayerPhoneMixin {
    @Inject(
        method = "extractRenderState(Lnet/minecraft/world/entity/Avatar;Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;F)V",
        at = @At("TAIL")
    )
    private void thephonemod$phoneOut(Avatar avatar, AvatarRenderState state, float partialTick, CallbackInfo ci) {
        PhoneLooks.Look look = !avatar.isInvisible() && !avatar.isSpectator() ? PhoneLooks.lookFor(avatar.getUUID()) : null;
        HumanoidArm side = avatar.getMainArm().getOpposite();
        ((PhoneLookHolder)state).thephonemod$setLook(look, side);
        if (look != null) {
            ItemModelResolver resolver = ((LivingRendererAccessor)this).thephonemod$itemModelResolver();
            if (side == HumanoidArm.LEFT) {
                resolver.updateForLiving(state.leftHandItemState, Compat.phoneStack(), ItemDisplayContext.NONE, avatar);
                state.leftHandItemStack = Compat.phoneStack();
                state.leftArmPose = ArmPose.ITEM;
            } else {
                resolver.updateForLiving(state.rightHandItemState, Compat.phoneStack(), ItemDisplayContext.NONE, avatar);
                state.rightHandItemStack = Compat.phoneStack();
                state.rightArmPose = ArmPose.ITEM;
            }

            ThirdPersonPhone.seen(avatar.getUUID());
        }
    }
}
