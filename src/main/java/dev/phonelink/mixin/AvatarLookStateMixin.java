package dev.phonelink.mixin;

import dev.phonelink.compat.PhoneLookHolder;
import dev.phonelink.net.PhoneLooks;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.world.entity.HumanoidArm;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(AvatarRenderState.class)
abstract class AvatarLookStateMixin implements PhoneLookHolder {
    @Unique
    private PhoneLooks.Look phonelink$look;
    @Unique
    private HumanoidArm phonelink$side = HumanoidArm.LEFT;

    @Override
    public PhoneLooks.Look phonelink$look() {
        return this.phonelink$look;
    }

    @Override
    public HumanoidArm phonelink$side() {
        return this.phonelink$side;
    }

    @Override
    public void phonelink$setLook(PhoneLooks.Look look, HumanoidArm side) {
        this.phonelink$look = look;
        this.phonelink$side = side;
    }
}
