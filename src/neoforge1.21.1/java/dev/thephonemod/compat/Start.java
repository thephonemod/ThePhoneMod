package dev.thephonemod.compat;

import dev.thephonemod.ThePhoneMod;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.GameShuttingDownEvent;

@Mod(value = "thephonemod", dist = Dist.CLIENT)
public final class Start {
    public Start(IEventBus bus) {
        bus.addListener(RegisterKeyMappingsEvent.class, e -> {
            Hooks.keys = e;
            ThePhoneMod.start();
            NeoForge.EVENT_BUS.addListener(ClientTickEvent.Post.class, t -> ThePhoneMod.tick());
            NeoForge.EVENT_BUS.addListener(GameShuttingDownEvent.class, s -> ThePhoneMod.stopping());
        });
    }
}
