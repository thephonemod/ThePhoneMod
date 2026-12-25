package dev.thephonemod.compat;

import dev.thephonemod.net.PhoneLooks;
import net.minecraft.world.entity.HumanoidArm;

public interface PhoneLookHolder {
    PhoneLooks.Look thephonemod$look();

    HumanoidArm thephonemod$side();

    void thephonemod$setLook(PhoneLooks.Look look, HumanoidArm arm);
}
