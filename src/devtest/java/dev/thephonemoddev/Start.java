package dev.thephonemoddev;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;

public final class Start implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        Driver d = new Driver();
        ClientTickEvents.START_CLIENT_TICK.register(mc -> Driver.freezeNow());
        ClientTickEvents.END_CLIENT_TICK.register(mc -> d.tick());
    }
}
