package dev.phonelink.compat;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.platform.Window;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.PoseStack.Pose;
import dev.phonelink.ThirdPersonPhone;
import dev.phonelink.games.Cosmetics;
import dev.phonelink.media.RenderQuirks;
import dev.phonelink.media.Shaders;
import dev.phonelink.net.PhoneLooks;
import dev.phonelink.ui.Gfx;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import org.joml.Matrix4f;

public final class PhoneScreenTexture {
    public static final Identifier ID = Identifier.fromNamespaceAndPath("phonelink", "phone_screen");
    private static TextureTarget target;
    private static Gpu.Canvas canvas;
    public static boolean drawing;
    private static Consumer<Gfx> waiting;
    private static int waitingW;
    private static int waitingH;
    private static float u1;
    private static float v1;
    private static final Texture TEXTURE = new Texture();
    private static int probing;
    public static boolean flipped = true;
    private static final Identifier WHITE = Identifier.fromNamespaceAndPath("phonelink", "textures/misc/white.png");

    private PhoneScreenTexture() {
    }

    public static RenderTarget target() {
        return target;
    }

    static void later(int w, int h, Consumer<Gfx> draw) {
        waiting = draw;
        waitingW = w;
        waitingH = h;
    }

    static void drawWaiting() {
        Consumer<Gfx> draw = waiting;
        waiting = null;
        if (draw != null) {
            render(waitingW, waitingH, draw);
        }
    }

    private static void render(int w, int h, Consumer<Gfx> draw) {
        Minecraft mc = Minecraft.getInstance();
        Window win = mc.getWindow();
        int fw = win.getWidth();
        int fh = win.getHeight();
        if (target == null) {
            target = Gpu.target("phonelink phone screen", fw, fh);
            TEXTURE.use(target);
            mc.getTextureManager().register(ID, TEXTURE);
            canvas = new Gpu.Canvas();
            RenderQuirks.phoneScreenRecreated();
        } else if (target.width != fw || target.height != fh) {
            target.resize(fw, fh);
            TEXTURE.use(target);
            RenderQuirks.phoneScreenRecreated();
        }

        Gpu.clear(target);
        canvas.draw(draw, () -> drawing = !RenderQuirks.debugForceScreenLeak, () -> drawing = false);
        double scale = win.getGuiScale();
        if (probing == 0 && RenderQuirks.phoneScreenCheckDue()) {
            probe((int)(w * scale), (int)(h * scale), Math.max(1, (int)(2.0 * scale)));
        }

        u1 = (float)(w * scale / target.width);
        v1 = (float)(h * scale / target.height);
    }

    private static void probe(int pw, int ph, int edge) {
        int[][] at = new int[][]{{pw / 2, ph / 2}, {pw / 2, target.height - 1 - ph / 2}, {edge, ph / 2}, {edge, target.height - 1 - ph / 2}};

        try {
            Gpu.Pixels buf = new Gpu.Pixels("phonelink phone screen check", Gpu.room(target, 4L * at.length));
            probing = at.length;

            for (int i = 0; i < at.length; i++) {
                int x = Math.min(at[i][0], target.width - 1);
                int y = Math.max(0, Math.min(at[i][1], target.height - 1));
                buf.copy(target, 4L * i, x, y, 1, 1, () -> {
                    if (--probing <= 0) {
                        boolean clear = true;

                        try {
                            for (int c : buf.read(at.length)) {
                                clear &= c == 0;
                            }
                        } catch (Throwable t) {
                            buf.close();
                            return;
                        }

                        buf.close();
                        RenderQuirks.phoneScreenProbed(clear);
                    }
                });
            }
        } catch (Throwable t) {
            probing = 0;
        }
    }

    public static Matrix4f handToCamera() {
        return new Matrix4f(RenderSystem.getModelViewStack());
    }

    public static boolean ready() {
        return target != null;
    }

    public static void drawQuad(PoseStack pose, SubmitNodeCollector collector) {
        if (target != null) {
            float x = 0.1875F;
            float y = 0.375F;
            float z = 0.03325F;
            boolean glRows = flipped && RenderQuirks.bottomRowFirst();
            float top = glRows ? 1.0F : 0.0F;
            float bottom = glRows ? 1.0F - v1 : v1;
            float right = u1;
            boolean shaders = Shaders.active();
            int light = shaders ? shaderLight : 15728880;
            int color = shaders ? gray(shaderDim) : -1;
            collector.submitCustomGeometry(pose, shaders ? shaderType(ID) : RenderTypes.beaconBeam(ID, false), (p, vc) -> {
                vertex(vc, p, -x, -y, z, 0.0F, bottom, light, color);
                vertex(vc, p, x, -y, z, right, bottom, light, color);
                vertex(vc, p, x, y, z, right, top, light, color);
                vertex(vc, p, -x, y, z, 0.0F, top, light, color);
            });
        }
    }

    public static int shaderLight = 15728880;
    public static float shaderDim = 1.0F;
    public static int shaderKind = 1;

    private static net.minecraft.client.renderer.rendertype.RenderType shaderType(net.minecraft.resources.Identifier id) {
        return switch (shaderKind) {
            case 1 -> RenderTypes.eyes(id);
            case 2 -> RenderTypes.beaconBeam(id, false);
            case 3 -> RenderTypes.entityTranslucentEmissive(id);
            case 4 -> RenderTypes.text(id);
            case 5 -> RenderTypes.beaconBeam(id, true);
            default -> RenderTypes.entitySolid(id);
        };
    }

    private static int gray(float v) {
        int c = Math.max(0, Math.min(255, Math.round(v * 255.0F)));
        return 0xFF000000 | c << 16 | c << 8 | c;
    }

    private static void vertex(VertexConsumer vc, Pose p, float x, float y, float z, float u, float v, int light, int color) {
        vc.addVertex(p, x, y, z).setColor(color).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(p, 0.0F, 0.0F, 1.0F);
    }

    public static void drawLook(PoseStack pose, SubmitNodeCollector collector, int light, PhoneLooks.Look look) {
        drawScreenQuads(pose, collector, ThirdPersonPhone.screen());
        PhoneRender.theirs(pose, collector, light, look);
    }

    private static void drawScreenQuads(PoseStack pose, SubmitNodeCollector collector, List<Cosmetics.Quad> quads) {
        collector.submitCustomGeometry(
            pose,
            Shaders.active() ? shaderType(WHITE) : RenderTypes.beaconBeam(WHITE, false),
            (p, vc) -> {
                for (Cosmetics.Quad q : quads) {
                    float[] v = q.xyz();

                    for (int i = 0; i < 12; i += 3) {
                        vc.addVertex(p, v[i], v[i + 1], v[i + 2])
                            .setColor(q.argb())
                            .setUv(0.5F, 0.5F)
                            .setOverlay(OverlayTexture.NO_OVERLAY)
                            .setLight(15728880)
                            .setNormal(p, 0.0F, 0.0F, 1.0F);
                    }
                }
            }
        );
    }

    private static final class Texture extends AbstractTexture {
        void use(TextureTarget t) {
            this.texture = t.getColorTexture();
            this.textureView = t.getColorTextureView();
            this.sampler = Gpu.smooth();
        }

        @Override
        public void close() {
        }
    }
}
