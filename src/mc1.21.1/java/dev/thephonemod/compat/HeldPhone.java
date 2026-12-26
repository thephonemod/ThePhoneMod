package dev.thephonemod.compat;

import dev.thephonemod.net.PhoneLooks;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.world.entity.Entity;

public final class HeldPhone {
    public static boolean firstPerson;

    private HeldPhone() {
    }

    public static PhoneLooks.Look look(Entity e) {
        if (firstPerson || !(e instanceof AbstractClientPlayer p) || p.isInvisible() || p.isSpectator()) {
            return null;
        }

        return PhoneLooks.lookFor(p.getUUID());
    }
}
