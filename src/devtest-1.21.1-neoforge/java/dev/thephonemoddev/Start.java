package dev.thephonemoddev;

import java.io.File;
import net.minecraft.client.Minecraft;
import net.minecraft.world.level.GameType;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.common.NeoForge;

@Mod("thephonemoddev")
public final class Start {
    public Start() {
        Driver d = new Driver();
        NeoForge.EVENT_BUS.addListener(ClientTickEvent.Pre.class, e -> Driver.freezeNow());
        NeoForge.EVENT_BUS.addListener(ClientTickEvent.Post.class, e -> {
            d.tick();
            if (new File("lan").delete()) {
                var s = Minecraft.getInstance().getSingleplayerServer();
                s.setUsesAuthentication(false);
                s.publishServer(GameType.CREATIVE, true, 25570);
                dev.thephonemod.net.PhoneLooks.debugWorld = dev.thephonemod.proto.Proto.Secure.sha256("phonelink-world|localhost:25570".getBytes());
            }
            if (new File("join").delete()) {
                dev.thephonemod.net.Share.Status s = new dev.thephonemod.net.Share.Status();
                s.active = true;
                s.server = "localhost:25570";
                dev.thephonemod.net.JoinServer.join(s);
            }
        });
    }
}
