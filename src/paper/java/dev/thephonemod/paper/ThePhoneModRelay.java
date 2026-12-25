package dev.thephonemod.paper;

import dev.thephonemod.relay.Hosted;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.logging.Level;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.plugin.java.JavaPlugin;

public final class ThePhoneModRelay extends JavaPlugin {
    private volatile Hosted relay;
    private int restarts;

    @Override
    public void onEnable() {
        saveDefaultConfig();

        try {
            bringOldPhones();
        } catch (Exception | LinkageError e) {
            getLogger().log(Level.WARNING, "Couldn't read what PixelPhone's relay kept; the old folder is untouched", e);
        }

        if (getConfig().getInt("port", 25590) == getServer().getPort()) {
            getLogger().severe("The relay can't use the Minecraft port. Put one of the server's other ports in plugins/ThePhoneModRelay/config.yml.");
            getServer().getPluginManager().disablePlugin(this);
            return;
        }

        if (start()) {
            getServer().getScheduler().runTaskTimer(this, this::look, 200L, 200L);
        } else {
            getServer().getPluginManager().disablePlugin(this);
        }
    }

    @Override
    public void onDisable() {
        Hosted r = relay;
        relay = null;
        if (r != null) {
            r.stop();
        }
    }

    private Path folder() {
        return getDataFolder().toPath();
    }

    private boolean start() {
        try {
            relay = Hosted.start(
                getConfig().getInt("port", 25590), folder(), Math.max(0, getConfig().getInt("history-days", 30)), getConfig().getInt("store-mb", 128),
                getConfig().getBoolean("check-players", true), line -> getLogger().info(line)
            );
            return true;
        } catch (Exception | LinkageError e) {
            getLogger().log(Level.SEVERE, "Couldn't start the relay", e);
            return false;
        }
    }

    private void look() {
        Hosted r = relay;
        if (r == null) {
            return;
        }

        if (r.ended()) {
            Throwable why = r.failure();
            if (restarts++ % 6 == 0) {
                getLogger().log(Level.WARNING, "The relay stopped; starting it again. Is its port one of the server's own, and free?", why);
            }

            relay = null;
            getServer().getScheduler().runTaskAsynchronously(this, () -> {
                r.stop();
                start();
            });
        } else if (r.running()) {
            restarts = 0;
        }
    }

    private void bringOldPhones() throws Exception {
        Path old = folder().resolveSibling("PixelPhoneRelay");
        if (!Files.isDirectory(old) || Files.exists(folder().resolve("phonelink-moving.txt")) || Files.exists(folder().resolve("old-phones.txt"))) {
            return;
        }

        int n = OldPhones.write(old, getServer().getWorldContainer().toPath().resolve("usercache.json"), folder().resolve("old-phones.txt"));
        if (n > 0) {
            getLogger().info("Found " + n + " phones from PixelPhone's relay");
        }
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        Hosted r = relay;
        if (r == null) {
            sender.sendMessage("The relay isn't running. The server log says why.");
            return true;
        }

        if (args.length == 0 || args[0].equalsIgnoreCase("status")) {
            sender.sendMessage((r.running() ? "The relay is running on port " + getConfig().getInt("port") : "The relay is starting") + ". Phones online: " + r.online());
            if (!r.key().isEmpty()) {
                sender.sendMessage("Its key: " + Hosted.shortKey(r.key()));
            }

            if (args.length > 0 && !(sender instanceof org.bukkit.entity.Player)) {
                sender.sendMessage("Public key: " + r.key());
            }

            return true;
        }

        String line = String.join(" ", args);
        getServer().getScheduler().runTaskAsynchronously(this, () -> {
            List<String> said = r.command(line);
            getServer().getScheduler().runTask(this, () -> said.forEach(sender::sendMessage));
        });
        return true;
    }
}
