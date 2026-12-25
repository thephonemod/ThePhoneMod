package dev.thephonemod.compat;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.platform.NativeImage;
import dev.thephonemod.ThePhoneMod;
import dev.thephonemod.media.RenderQuirks;
import dev.thephonemod.media.WebView;
import dev.thephonemod.ui.Gfx;
import dev.thephonemod.video.GameSounds;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.Supplier;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.KeyMapping.Category;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance.Attenuation;
import net.minecraft.client.sounds.SoundEventListener;
import net.minecraft.client.sounds.WeighedSoundEvents;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import org.lwjgl.system.MemoryUtil;

public final class Compat {
    public static final int MOD_CONTROL = 192;
    public static final int MOD_ALT = 768;
    public static final int MOD_SUPER = 3072;
    private static Category keyCategory;
    private static ItemStack phone;
    private static final Map<String, ItemStack> icons = new HashMap<>();

    private Compat() {
    }

    public static void registerKey(KeyMapping key) {
        Game.registerKey(key);
    }

    public static void registerHud() {
        Game.addToHud(Identifier.fromNamespaceAndPath("thephonemod", "phone_hud"), g -> ThePhoneMod.ui().renderHud(g));
    }

    public static RenderTarget mainTarget() {
        return Game.mainTarget();
    }

    public static void resizeMainTarget(int w, int h) {
        mainTarget().resize(w, h);
    }

    public static void leaveWorld(Component why) {
        Minecraft.getInstance().disconnectFromWorld(why);
    }

    public static void openPhone() {
        Minecraft mc = Minecraft.getInstance();
        Screen current = currentScreen();
        if (!(current instanceof PhoneScreen)) {
            Game.setScreen(new PhoneScreen(mc.level == null ? current : null));
        }
    }

    public static boolean phoneOpen() {
        return currentScreen() instanceof PhoneScreen;
    }

    public static void clearScreen() {
        ThePhoneMod.ui().closingOnPurpose = true;

        try {
            Game.setScreen(null);
        } finally {
            ThePhoneMod.ui().closingOnPurpose = false;
        }
    }

    public static void closeScreen() {
        ThePhoneMod.ui().closingOnPurpose = true;

        try {
            Minecraft mc = Minecraft.getInstance();
            Screen back = currentScreen() instanceof PhoneScreen p && mc.level == null ? p.parent : null;
            Game.setScreen(back);
        } finally {
            ThePhoneMod.ui().closingOnPurpose = false;
        }
    }

    public static void registerMenuHooks() {
        Game.addToMenus(
            s -> s instanceof TitleScreen || s instanceof JoinMultiplayerScreen, "Phone", Compat::openPhone, ThePhoneMod.openKey, g -> ThePhoneMod.ui().renderHud(g)
        );
    }

    public static boolean isHudHidden() {
        return Game.hudHidden();
    }

    public static Screen currentScreen() {
        return Game.screen();
    }

    public static DynamicTexture newTexture(Supplier<String> label, NativeImage image, boolean smooth) {
        return !smooth ? new DynamicTexture(label, image) : new DynamicTexture(label, image) {
            {
                this.sampler = Gpu.smooth();
            }
        };
    }

    public static String textInputActive() {
        return Input.typing();
    }

    public static Object textureId(String path) {
        return Identifier.fromNamespaceAndPath("thephonemod", path);
    }

    public static Object createTexture(Object id, int w, int h, boolean smooth) {
        DynamicTexture t = newTexture(() -> "thephonemod " + id, new NativeImage(w, h, false), smooth);
        Minecraft.getInstance().getTextureManager().register((Identifier)id, t);
        return t;
    }

    public static void releaseTexture(Object id) {
        Minecraft.getInstance().getTextureManager().release((Identifier)id);
    }

    public static int argb(NativeImage img, int x, int y) {
        return img.getPixel(x, y);
    }

    public static void takeScreenshot(Consumer<NativeImage> then) {
        Screenshot.takeScreenshot(mainTarget(), then::accept);
    }

    public static void saveScreenshot(String name, Runnable then) {
        Minecraft mc = Minecraft.getInstance();
        Screenshot.grab(mc.gameDirectory, name, mainTarget(), 1, msg -> then.run());
    }

    public static UUID myId() {
        return Minecraft.getInstance().getUser().getProfileId();
    }

    public static float partialTick() {
        return Minecraft.getInstance().getDeltaTracker().getGameTimeDeltaPartialTick(false);
    }

    public static KeyMapping createKey(String name, int key) {
        if (keyCategory == null) {
            keyCategory = Category.register(Identifier.fromNamespaceAndPath("thephonemod", "phone"));
        }

        return Input.mapping(name, key, keyCategory);
    }

    public static boolean keyMatches(KeyMapping k, int key, int scancode) {
        return k.matches(Input.event(key, scancode));
    }

    public static void sendKey(int key, boolean down) {
        if (down) {
            currentScreen().keyPressed(Input.event(key, 0));
        } else {
            currentScreen().keyReleased(Input.event(key, 0));
        }
    }

    public static void createTestWorld(String name, Screen parent) {
        Minecraft.getInstance()
            .createWorldOpenFlows()
            .createFreshLevel(name, Game.testLevel(name), WorldOptions.defaultWithRandomSeed(), WorldPresets::createNormalWorldDimensions, parent);
    }

    public static void uploadTexture(Object texture, int[] abgr, int w, int h) {
        DynamicTexture t = (DynamicTexture)texture;
        MemoryUtil.memIntBuffer(t.getPixels().getPointer(), w * h).put(abgr, 0, w * h);
        t.upload();
    }

    public static int[] argbPixels(NativeImage img) {
        return img.getPixels();
    }

    public static ItemStack phoneStack() {
        if (phone == null) {
            ItemStack s = new ItemStack(Items.PAPER);
            s.set(DataComponents.ITEM_MODEL, Identifier.fromNamespaceAndPath("thephonemod", "phone"));
            phone = s;
        }

        return phone;
    }

    public static Object itemStack(String id, int count) {
        return icons.computeIfAbsent(id + "#" + count, k -> {
            Identifier key = Identifier.tryParse(id);
            Item item = key == null ? Items.AIR : BuiltInRegistries.ITEM.getValue(key);
            return new ItemStack(item, Math.max(1, count));
        });
    }

    public static void renderPhoneScreen(int w, int h, Consumer<Gfx> draw) {
        PhoneScreenTexture.later(w, h, draw);
    }

    public static void drawWaitingScreen() {
        PhoneScreenTexture.drawWaiting();
    }

    public static boolean phoneScreenBroken() {
        return RenderQuirks.phoneScreenBroken();
    }

    public static boolean phoneScreenReady() {
        return PhoneScreenTexture.ready();
    }

    public static String debugDumpPhoneScreen() {
        return "n/a";
    }

    public static boolean keyDown(int key) {
        return Input.down(key);
    }

    public static String keyName(int key) {
        return Input.name(key);
    }

    public static void openPictureDialog(String title, Consumer<String> then) {
        Input.openFile(title, "Pictures", "png;jpg;jpeg;gif", then);
    }

    public static void openFileDialog(String title, Consumer<String> then) {
        Input.openFile(title, "Files", "*", then);
    }

    public static void openVideoDialog(String title, Consumer<String> then) {
        Input.openFile(title, "Videos", "mp4", then);
    }

    // What a press of this key looks like to the game. For testing
    public static void pressKey(int key) {
        KeyMapping.click(Input.pressed(key));
    }

    public static long worldClock() {
        return Game.clock(Minecraft.getInstance().level);
    }

    public static void openUrl(String url) {
        Input.openUrl(url);
    }

    public static WebView.Backend webBackend() {
        return webBackend("webview");
    }

    public static WebView.Backend webBackend(String texture) {
        if (!Loader.has("mcef-modern")) {
            return null;
        } else if (System.getProperty("os.name", "").toLowerCase(Locale.ROOT).contains("mac")) {
            ThePhoneMod.LOG.info("The Phone Mod: MCEF Modern is installed, but it freezes the game on macOS; the phone uses its own video player");
            return null;
        } else {
            return new McefPlayer(texture);
        }
    }

    public static void listenToSounds(final GameSounds.Sink sink) {
        Minecraft.getInstance()
            .getSoundManager()
            .addListener(
                new SoundEventListener() {
                    @Override
                    public void onPlaySound(SoundInstance s, WeighedSoundEvents w, float range) {
                        try {
                            sink.onSound(
                                s,
                                s.getIdentifier().toString(),
                                s.getSource().getName(),
                                s.getVolume(),
                                s.getPitch(),
                                s.getX(),
                                s.getY(),
                                s.getZ(),
                                s.isRelative(),
                                s.getAttenuation() != Attenuation.NONE,
                                s.isLooping()
                            );
                        } catch (RuntimeException ignored) {
                        }
                    }
                }
            );
    }

    public static Object playSound(
        String id, String source, float volume, float pitch, double x, double y, double z, boolean relative, Consumer<Object> beforePlay
    ) {
        Identifier loc = Identifier.tryParse(id);
        if (loc == null) {
            return null;
        }

        SoundSource src = SoundSource.MASTER;

        for (SoundSource s : SoundSource.values()) {
            if (s.getName().equals(source)) {
                src = s;
            }
        }

        SimpleSoundInstance inst = new SimpleSoundInstance(
            loc, src, volume, pitch, RandomSource.create(), false, 0, relative ? Attenuation.NONE : Attenuation.LINEAR, x, y, z, relative
        );
        beforePlay.accept(inst);
        Minecraft.getInstance().getSoundManager().play(inst);
        return inst;
    }

    public static boolean invertMouseY() {
        return Minecraft.getInstance().options.invertMouseY().get();
    }
}
