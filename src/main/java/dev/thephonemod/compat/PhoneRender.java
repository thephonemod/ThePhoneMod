package dev.thephonemod.compat;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.thephonemod.HandPhone;
import dev.thephonemod.games.CharmSwing;
import dev.thephonemod.games.Cosmetics;
import dev.thephonemod.games.PhoneMesh;
import dev.thephonemod.net.PhoneLooks;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import org.joml.Matrix4f;

public final class PhoneRender {
    private static final Identifier WHITE = Identifier.fromNamespaceAndPath("thephonemod", "textures/misc/white.png");
    private static final int FULL = 15728880;
    private static final CharmSwing ONE = new CharmSwing();
    private static final CharmSwing TWO = new CharmSwing();
    private static long last;
    private static float lastYaw;
    private static float lastPitch;

    private PhoneRender() {
    }

    public static void mine(PoseStack pose, SubmitNodeCollector out, int light) {
        PhoneLooks.Look look = PhoneLooks.mine();
        swing();
        draw(pose, out, light, look, new float[]{ONE.side(), ONE.tilt(), TWO.side(), TWO.tilt()});
    }

    public static void theirs(PoseStack pose, SubmitNodeCollector out, int light, PhoneLooks.Look look) {
        float t = System.currentTimeMillis() % 1_000_000L / 1000.0F;
        draw(pose, out, light, look, new float[]{
            (float)Math.sin(t * 2.3F) * 7.0F, (float)Math.cos(t * 1.7F) * 5.0F, (float)Math.sin(t * 1.9F + 2.0F) * 7.0F, (float)Math.cos(t * 1.4F + 1.0F) * 5.0F
        });
    }

    private static void swing() {
        LocalPlayer p = Minecraft.getInstance().player;
        if (p == null) {
            return;
        }

        long now = System.nanoTime();
        float dt = last == 0L ? 0.0F : (now - last) / 1.0E9F;
        last = now;
        float dYaw = Mth.wrapDegrees(p.getYRot() - lastYaw);
        float dPitch = p.getXRot() - lastPitch;
        lastYaw = p.getYRot();
        lastPitch = p.getXRot();
        if (dt > 0.5F) {
            dYaw = dPitch = 0.0F;
        }

        float speed = (float)p.getDeltaMovement().horizontalDistance();
        float[] turn = HandPhone.tilt();
        ONE.update(dt, turn[0], turn[1], dYaw, dPitch, speed);
        TWO.update(dt, turn[0], turn[1], dYaw * 1.2F, dPitch * 0.8F, speed * 1.1F);
    }

    private static void draw(PoseStack pose, SubmitNodeCollector out, int light, PhoneLooks.Look look, float[] swing) {
        PhoneMesh.Mesh m = PhoneMesh.phone(look.finish(), look.design(), look.topper());
        quads(pose, out, m.quads(), light);
        quads(pose, out, m.lit(), FULL);
        if (look.charm() != null || look.charm2() != null) {
            List<Cosmetics.Quad> loop = new ArrayList<>();
            PhoneMesh.loop(loop, look.design());
            quads(pose, out, loop, light);
            if (look.charm2() != null) {
                charm(pose, out, light, look, look.charm2(), look.strap2(), true, swing[2] + 6.0F, swing[3]);
            }

            if (look.charm() != null) {
                charm(pose, out, light, look, look.charm(), look.strap(), false, swing[0], swing[1]);
            }
        }
    }

    private static void charm(PoseStack pose, SubmitNodeCollector out, int light, PhoneLooks.Look look, Cosmetics.Item item, int strap, boolean second, float side, float tilt) {
        PhoneMesh.Mesh m = PhoneMesh.charm(item, strap, second);
        float[] at = PhoneMesh.ring(look.design());
        float[] size = PhoneMesh.charmSize(item);
        float length = PhoneMesh.beads(second) * 0.6F * PhoneMesh.P + size[1] / 2.0F;
        float least = (float)Math.toDegrees(Math.asin(Math.min(1.0F, size[0] / length)));
        float out2 = Math.max(least, side);
        pose.pushPose();
        pose.translate(at[0], at[1], at[2]);
        pose.mulPose(new Matrix4f().rotateZ((float)Math.toRadians(-out2)).rotateX((float)Math.toRadians(tilt)));
        quads(pose, out, m.quads(), light);
        pose.popPose();
    }

    static void quads(PoseStack pose, SubmitNodeCollector out, List<Cosmetics.Quad> quads, int light) {
        if (!quads.isEmpty()) {
            Gpu.submit(out, pose, RenderTypes.entitySolid(WHITE), (p, vc) -> {
                for (Cosmetics.Quad q : quads) {
                    float[] v = q.xyz();

                    for (int i = 0; i < 12; i += 3) {
                        vc.addVertex(p, v[i], v[i + 1], v[i + 2])
                            .setColor(q.argb())
                            .setUv(0.5F, 0.5F)
                            .setOverlay(OverlayTexture.NO_OVERLAY)
                            .setLight(light)
                            .setNormal(p, q.nx(), q.ny(), q.nz());
                    }
                }
            });
        }
    }
}
