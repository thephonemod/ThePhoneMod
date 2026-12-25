package dev.thephonemod.mixin;

import dev.thephonemod.compat.PhoneLookHolder;
import dev.thephonemod.net.PhoneLooks;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.world.entity.HumanoidArm;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(AvatarRenderState.class)
abstract class AvatarLookStateMixin implements PhoneLookHolder {
    @Unique
    private PhoneLooks.Look thephonemod$look;
    @Unique
    private HumanoidArm thephonemod$side = HumanoidArm.LEFT;

    @Override
    public PhoneLooks.Look thephonemod$look() {
        return this.thephonemod$look;
    }

    @Override
    public HumanoidArm thephonemod$side() {
        return this.thephonemod$side;
    }

    @Override
    public void thephonemod$setLook(PhoneLooks.Look look, HumanoidArm side) {
        this.thephonemod$look = look;
        this.thephonemod$side = side;
    }
}
