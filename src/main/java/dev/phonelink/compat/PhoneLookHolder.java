package dev.phonelink.compat;

import dev.phonelink.net.PhoneLooks;
import net.minecraft.world.entity.HumanoidArm;

public interface PhoneLookHolder {
    PhoneLooks.Look phonelink$look();

    HumanoidArm phonelink$side();

    void phonelink$setLook(PhoneLooks.Look look, HumanoidArm arm);
}
