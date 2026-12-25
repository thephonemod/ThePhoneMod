package dev.thephonemod.compat;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.thephonemod.Config;
import dev.thephonemod.HandPhone;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemStack;
import org.joml.Matrix4f;

public final class HandDraw {
    private HandDraw() {
    }

    public interface Arm {
        void draw(HumanoidArm side);
    }

    public static boolean draw(InteractionHand hand, ItemStack stack, PoseStack pose, SubmitNodeCollector buffers, int light, Arm arm) {
        if (hand != InteractionHand.OFF_HAND) {
            return false;
        }

        if (HandPhone.skipHandThisPass()) {
            return true;
        }

        HandPhone.update();
        if (!HandPhone.visible()) {
            return stack == Compat.phoneStack();
        }

        Matrix4f base = HandPhone.steady(new Matrix4f(pose.last().pose()));
        Matrix4f phone = new Matrix4f(base).mul(HandPhone.phoneMatrix());
        if (Minecraft.getInstance().player != null) {
            pose.pushPose();
            pose.last().pose().set(phone);
            phone.normal(pose.last().normal());
            PhoneRender.mine(pose, buffers, light);
            PhoneScreenTexture.drawQuad(pose, buffers);
            HandPhone.drawnAt(PhoneScreenTexture.handToCamera().mul(phone));
            pose.popPose();
        }

        // After the phone, so a see-through arm doesn't hide it
        pose.pushPose();
        pose.last().pose().set(new Matrix4f(base).mul(HandPhone.armMatrix()));
        HandPhone.drawingArm = true;

        try {
            if (Config.handArm != 3) {
                arm.draw(HandPhone.side());
            }
        } finally {
            HandPhone.drawingArm = false;
        }

        pose.popPose();

        return true;
    }
}
