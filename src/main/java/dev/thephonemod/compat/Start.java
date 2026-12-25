package dev.thephonemod.compat;

import dev.thephonemod.ThePhoneMod;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;

public final class Start implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        ThePhoneMod.start();
        ClientTickEvents.END_CLIENT_TICK.register(mc -> ThePhoneMod.tick());
        ClientLifecycleEvents.CLIENT_STOPPING.register(mc -> ThePhoneMod.stopping());
    }
}
