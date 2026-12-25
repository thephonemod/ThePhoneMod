package dev.phonelink.compat;

import dev.phonelink.PhoneLink;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;

public final class Start implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        PhoneLink.start();
        ClientTickEvents.END_CLIENT_TICK.register(mc -> PhoneLink.tick());
        ClientLifecycleEvents.CLIENT_STOPPING.register(mc -> PhoneLink.stopping());
    }
}
