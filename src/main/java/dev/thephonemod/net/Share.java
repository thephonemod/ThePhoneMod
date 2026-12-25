package dev.thephonemod.net;

import dev.thephonemod.Config;
import dev.thephonemod.PhoneData;
import dev.thephonemod.ThePhoneMod;
import dev.thephonemod.compat.Compat;
import dev.thephonemod.proto.Proto;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractFurnaceScreen;
import net.minecraft.client.gui.screens.inventory.AnvilScreen;
import net.minecraft.client.gui.screens.inventory.BrewingStandScreen;
import net.minecraft.client.gui.screens.inventory.ContainerScreen;
import net.minecraft.client.gui.screens.inventory.CraftingScreen;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.client.gui.screens.inventory.EnchantmentScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.gui.screens.inventory.MerchantScreen;
import net.minecraft.client.gui.screens.inventory.ShulkerBoxScreen;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ShieldItem;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;

public final class Share {
    static final int FORMAT = 1;
    private static final int EVERY_TICKS = 60;
    public static final long STALE_MS = 10000L;
    public static final Map<UUID, Status> friends = new ConcurrentHashMap<>();
    private static int ticks;
    private static List<UUID> lastRecipients = List.of();
    private static String lastServer = "";
    public static String debugServer;
    public static volatile int sentCount;
    private static long lastMoved = System.currentTimeMillis();
    private static double lastX;
    private static double lastY;
    private static double lastZ;
    private static float lastYaw;
    private static float lastPitch;
    public static final String SINGLEPLAYER = "singleplayer: ";

    private Share() {
    }

    public static String currentServer() {
        if (debugServer != null) {
            return debugServer;
        }

        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            return "";
        }

        if (mc.hasSingleplayerServer()) {
            IntegratedServer srv = mc.getSingleplayerServer();
            String name = srv == null ? "" : srv.getWorldData().getLevelName().trim();
            return "singleplayer: " + (name.isEmpty() ? "World" : name);
        }

        ServerData server = mc.getCurrentServer();
        if (server != null && server.ip != null) {
            String ip = server.ip.trim().toLowerCase(Locale.ROOT);
            if (ip.endsWith(":25565")) {
                ip = ip.substring(0, ip.length() - 6);
            }

            return ip;
        } else {
            return "";
        }
    }

    public static String label(String server) {
        return server.startsWith("singleplayer: ") ? "Singleplayer · " + server.substring("singleplayer: ".length()) : server;
    }

    public static String where(String server) {
        return server.startsWith("singleplayer: ") ? "in " + server.substring("singleplayer: ".length()) : "on " + server;
    }

    public static List<UUID> recipients(String server) {
        List<UUID> out = new ArrayList<>();
        if (server.isEmpty()) {
            return out;
        }

        for (UUID id : Config.shareTrust(server)) {
            PhoneData.Contact c = ThePhoneMod.data.contacts.get(id);
            if (c != null && c.mutual()) {
                out.add(id);
            }
        }

        return out;
    }

    public static void tick() {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer p = mc.player;
        if (p != null) {
            noteMovement(p);
        }

        if (++ticks % 60 == 0 && ThePhoneMod.relay.online()) {
            String server = currentServer();
            List<UUID> to = p == null ? List.of() : recipients(server);
            List<UUID> stopped = new ArrayList<>();

            for (UUID id : lastRecipients) {
                if (!to.contains(id) || !server.equals(lastServer)) {
                    stopped.add(id);
                }
            }

            if (!stopped.isEmpty()) {
                send(stopped, Proto.w().i(1).z(false).s(lastServer).done());
            }

            if (!to.isEmpty()) {
                try {
                    send(to, status(mc, p, server));
                    sentCount++;
                } catch (RuntimeException e) {
                    ThePhoneMod.LOG.warn("The Phone Mod: couldn't read your status to share", e);
                }
            }

            lastRecipients = to;
            lastServer = server;
        }
    }

    private static void send(List<UUID> to, byte[] status) {
        Proto.Writer w = Proto.w().i(to.size());

        for (UUID id : to) {
            w.u(id);
        }

        ThePhoneMod.relay.send((byte)26, w.b(status).done());
    }

    private static byte[] status(Minecraft mc, LocalPlayer p, String server) {
        Proto.Writer w = Proto.w().i(1).z(true).s(server);
        w.s(keyName(String.valueOf(p.level().dimension())));
        String biome = p.level().getBiome(p.blockPosition()).unwrapKey().map(k -> keyName(String.valueOf(k))).orElse("");
        w.s(biome);
        w.d(p.getX()).d(p.getY()).d(p.getZ());
        w.s(p.getDirection().toString().toLowerCase(Locale.ROOT));
        w.f(p.getHealth()).f(p.getMaxHealth());
        w.i(p.getFoodData().getFoodLevel()).i(p.getArmorValue()).i(p.experienceLevel);
        w.s(activity(mc, p));
        w.s(p.getMainHandItem().isEmpty() ? "" : p.getMainHandItem().getHoverName().getString());
        Inventory inv = p.getInventory();
        int n = Math.min(41, inv.getContainerSize());
        List<int[]> filled = new ArrayList<>();

        for (int i = 0; i < n; i++) {
            if (!inv.getItem(i).isEmpty()) {
                filled.add(new int[]{i});
            }
        }

        w.i(filled.size());

        for (int[] f : filled) {
            ItemStack st = inv.getItem(f[0]);
            w.i(f[0]).s(String.valueOf(BuiltInRegistries.ITEM.getKey(st.getItem()))).i(st.getCount());
        }

        return w.done();
    }

    public static String biomeOf(LocalPlayer p) {
        String id = p.level().getBiome(p.blockPosition()).unwrapKey().map(k -> keyName(String.valueOf(k))).orElse("");
        return id.isEmpty() ? "Somewhere" : pretty(id);
    }

    static String keyName(String key) {
        int slash = key.lastIndexOf(" / ");
        String id = slash >= 0 ? key.substring(slash + 3) : key;
        if (id.endsWith("]")) {
            id = id.substring(0, id.length() - 1);
        }

        int colon = id.indexOf(':');
        return colon >= 0 && id.startsWith("minecraft:") ? id.substring(colon + 1) : id;
    }

    private static void noteMovement(LocalPlayer p) {
        if (Math.abs(p.getX() - lastX) > 0.05
            || Math.abs(p.getY() - lastY) > 0.05
            || Math.abs(p.getZ() - lastZ) > 0.05
            || Math.abs(p.getYRot() - lastYaw) > 1.0F
            || Math.abs(p.getXRot() - lastPitch) > 1.0F) {
            lastMoved = System.currentTimeMillis();
        }

        lastX = p.getX();
        lastY = p.getY();
        lastZ = p.getZ();
        lastYaw = p.getYRot();
        lastPitch = p.getXRot();
    }

    static String activity(Minecraft mc, LocalPlayer p) {
        Screen screen = Compat.currentScreen();
        if (Compat.phoneOpen()) {
            return "On their phone";
        }

        if (screen instanceof InventoryScreen || screen instanceof CreativeModeInventoryScreen) {
            return "Sorting their inventory";
        }

        if (screen instanceof CraftingScreen) {
            return "Crafting";
        }

        if (screen instanceof AbstractFurnaceScreen) {
            return "Smelting";
        }

        if (screen instanceof EnchantmentScreen) {
            return "Enchanting";
        }

        if (screen instanceof AnvilScreen) {
            return "Using an anvil";
        }

        if (screen instanceof MerchantScreen) {
            return "Trading with a villager";
        }

        if (screen instanceof BrewingStandScreen) {
            return "Brewing";
        }

        if (screen instanceof ContainerScreen || screen instanceof ShulkerBoxScreen) {
            return "Looking in a chest";
        }

        if (screen instanceof ChatScreen) {
            return "Typing in chat";
        }

        if (p.isSleeping()) {
            return "Sleeping";
        }

        if (p.isDeadOrDying()) {
            return "Respawning";
        }

        if (mc.gameMode != null && mc.gameMode.isDestroying() && mc.hitResult instanceof BlockHitResult hit) {
            return "Mining " + p.level().getBlockState(hit.getBlockPos()).getBlock().getName().getString().toLowerCase(Locale.ROOT);
        }

        if (mc.options.keyAttack.isDown() && mc.hitResult instanceof EntityHitResult hit) {
            return "Fighting " + hit.getEntity().getName().getString();
        }

        if (p.hurtTime > 0) {
            return "Taking damage";
        }

        if (p.isUsingItem()) {
            ItemStack use = p.getUseItem();
            String name = use.getHoverName().getString();
            return use.getItem() instanceof ShieldItem ? "Blocking with a shield" : "Using " + name;
        }

        if (p.isPassenger() && p.getVehicle() != null) {
            return "Riding " + p.getVehicle().getName().getString().toLowerCase(Locale.ROOT);
        }

        if (p.isFallFlying()) {
            return "Flying with an elytra";
        }

        if (p.getAbilities().flying) {
            return "Flying";
        }

        if (!p.isSwimming() && !p.isInWater()) {
            if (System.currentTimeMillis() - lastMoved > 60000L) {
                return "AFK";
            } else if (p.isSprinting()) {
                return "Running";
            } else if (p.isShiftKeyDown()) {
                return "Sneaking";
            } else {
                return System.currentTimeMillis() - lastMoved < 1500L ? "Walking around" : "Standing around";
            }
        } else {
            return "Swimming";
        }
    }

    public static void onShare(UUID from, String name, byte[] payload) throws IOException {
        PhoneData.Contact c = ThePhoneMod.data.contacts.get(from);
        if (c != null && c.mutual()) {
            Proto.Reader r = new Proto.Frame((byte)0, payload).reader();
            if (r.i() == 1) {
                Status s = new Status();
                s.id = from;
                s.name = name;
                s.active = r.z();
                s.server = r.s();
                s.receivedAt = System.currentTimeMillis();
                if (s.active) {
                    s.dimension = r.s();
                    s.biome = r.s();
                    s.x = r.d();
                    s.y = r.d();
                    s.z = r.d();
                    s.facing = r.s();
                    s.health = r.f();
                    s.maxHealth = r.f();
                    s.food = r.i();
                    s.armor = r.i();
                    s.xpLevel = r.i();
                    s.activity = r.s();
                    s.held = r.s();
                    int n = Math.min(r.i(), 64);

                    for (int i = 0; i < n; i++) {
                        int slot = r.i();
                        String id = r.s();
                        int count = r.i();
                        if (slot >= 0 && slot < 64 && id.matches("[a-z0-9_.-]+:[a-z0-9_./-]+")) {
                            s.slots.put(slot, new Slot(id, Math.max(0, Math.min(count, 99))));
                        }
                    }
                } else {
                    Status old = friends.get(from);
                    if (old != null) {
                        old.active = false;
                        old.receivedAt = s.receivedAt;
                        return;
                    }
                }

                friends.put(from, s);
            }
        }
    }

    public static List<Status> list() {
        List<Status> l = new ArrayList<>(friends.values());
        l.removeIf(s -> {
            PhoneData.Contact c = ThePhoneMod.data.contacts.get(s.id);
            return c == null || !c.mutual();
        });
        l.sort(Comparator.comparing(s -> s.name.toLowerCase(Locale.ROOT)));
        return l;
    }

    public static void setTrusted(String server, UUID id, boolean on) {
        Set<UUID> set = new LinkedHashSet<>(Config.shareTrust(server));
        if (on) {
            if (set.add(id)) {
                dev.thephonemod.games.Rewards.count("shares");
            }
        } else {
            set.remove(id);
        }

        Config.setShareTrust(server, set);
        Config.save();
    }

    public static String pretty(String id) {
        if (id.isEmpty()) {
            return "";
        }

        String s = switch (id) {
            case "overworld" -> "Overworld";
            case "the_nether" -> "Nether";
            case "the_end" -> "End";
            default -> id.substring(id.indexOf(':') + 1).replace('_', ' ');
        };
        return Character.toUpperCase(s.charAt(0)) + s.substring(1);
    }

    public record Slot(String id, int count) {
    }

    public static final class Status {
        public UUID id;
        public String name = "";
        public boolean active;
        public String server = "";
        public String dimension = "";
        public String biome = "";
        public String activity = "";
        public String held = "";
        public String facing = "";
        public double x;
        public double y;
        public double z;
        public float health;
        public float maxHealth;
        public int food;
        public int armor;
        public int xpLevel;
        public final Map<Integer, Slot> slots = new TreeMap<>();
        public long receivedAt;

        public boolean fresh() {
            return this.active && System.currentTimeMillis() - this.receivedAt < 10000L;
        }
    }
}
