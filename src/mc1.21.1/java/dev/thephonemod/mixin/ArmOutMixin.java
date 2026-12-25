package dev.thephonemod.mixin;

import dev.thephonemod.HandPhone;
import dev.thephonemod.media.Capture;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(HumanoidModel.class)
public abstract class ArmOutMixin {
    @Shadow
    @Final
    public ModelPart head;
    @Shadow
    @Final
    public ModelPart leftArm;
    @Shadow
    @Final
    public ModelPart rightArm;
    private boolean thephonemod$scaled;

    @Inject(method = "setupAnim(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V", at = @At("TAIL"))
    private void thephonemod$armOut(LivingEntity who, float walk, float speed, float age, float yaw, float pitch, CallbackInfo ci) {
        if (this.thephonemod$scaled) {
            this.leftArm.yScale = 1.0F;
            this.rightArm.yScale = 1.0F;
            this.thephonemod$scaled = false;
        }

        LocalPlayer p = Minecraft.getInstance().player;
        if (p != null && who == p && Capture.armOutOnBody()) {
            boolean left = p.getMainArm() == HumanoidArm.RIGHT;
            float[] r = HandPhone.selfieArm(this.head.xRot, this.head.yRot, left);
            ModelPart arm = left ? this.leftArm : this.rightArm;
            arm.xRot = r[0];
            arm.yRot = r[1];
            arm.zRot = r[2];
            if (r[3] < 1.0F) {
                arm.yScale = r[3];
                this.thephonemod$scaled = true;
            }
        }
    }
}
