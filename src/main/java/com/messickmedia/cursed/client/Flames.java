package com.messickmedia.cursed.client;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderStateShard;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.util.Mth;
import org.joml.Vector3f;

import com.messickmedia.cursed.Net;
import com.messickmedia.cursed.Sorcerer;

/** Cursed energy: flames that cling to the part they were sent to, dark at the root, bright at the rim, in the color of the one who burns. */
final class Flames extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
    static ShaderInstance shader;

    private abstract static class Kind extends RenderType {
        private Kind() { super("", DefaultVertexFormat.POSITION_TEX_COLOR, VertexFormat.Mode.QUADS, 0, false, false, () -> {}, () -> {}); }

        static final RenderType FLAME = create("cursedflow_flame", DefaultVertexFormat.POSITION_TEX_COLOR, VertexFormat.Mode.QUADS, 4096, false, true, CompositeState.builder()
                .setShaderState(new RenderStateShard.ShaderStateShard(() -> shader))
                .setTransparencyState(new RenderStateShard.TransparencyStateShard("cursedflow_ink", () -> {
                    RenderSystem.enableBlend();
                    RenderSystem.blendFunc(GlStateManager.SourceFactor.ONE, GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA);
                }, () -> {
                    RenderSystem.disableBlend();
                    RenderSystem.defaultBlendFunc();
                })).setCullState(NO_CULL).setWriteMaskState(COLOR_WRITE).setDepthTestState(LEQUAL_DEPTH_TEST).createCompositeState(false));
    }

    Flames(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> r) { super(r); }

    private static final Vector3f UP = new Vector3f(), RIGHT = new Vector3f(), P = new Vector3f();

    @Override
    public void render(PoseStack ps, MultiBufferSource b, int light, AbstractClientPlayer e, float swing, float amount, float pt, float age, float yaw, float pitch) {
        if (e.isInvisible() || !(Fx.LOOKS.get(e.getId()) instanceof Net.Look l) || l.flow() == Sorcerer.OFF || shader == null) return;
        var cam = Minecraft.getInstance().gameRenderer.getMainCamera();
        double far = cam.getPosition().distanceTo(e.position());
        if (far > 64) return;
        // up in the picture is up in the world, blown back by his own speed
        var v = e.getPosition(pt).subtract(e.xo, e.yo, e.zo);
        Vector3f look = cam.getLookVector();
        UP.set((float) -v.x * 1.6F, 1, (float) -v.z * 1.6F);
        UP.sub(new Vector3f(look).mul(look.dot(UP) * 0.75F)).normalize();
        RIGHT.set(look).cross(UP).normalize();
        PlayerModel<AbstractClientPlayer> m = getParentModel();
        VertexConsumer c = b.getBuffer(Kind.FLAME);
        float heat = Poses.heat(e.getId()), zone = l.zone() ? 0.35F : 0;
        String g = Poses.glow(e.getId());
        int f = l.flow(), seed = e.getId() * 13 % 97, n = far > 24 ? 2 : far > 10 ? 3 : 4;
        float thin = (f == Sorcerer.FULL ? 0.92F : 1) * (Poses.inside ? 0.55F : 1);
        if (f == Sorcerer.FISTS || f == Sorcerer.FULL) {
            limb(ps, c, m.rightArm, 6.4F, 10.6F, n, 0.215F * thin * (1 + (g.contains("R") ? heat : 0) * 0.65F + zone), l.color(), seed);
            limb(ps, c, m.leftArm, 6.4F, 10.6F, n, 0.215F * thin * (1 + (g.contains("L") ? heat : 0) * 0.65F + zone), l.color(), seed + 10);
        }
        if ((f == Sorcerer.FISTS || f == Sorcerer.FULL) && com.messickmedia.cursed.Fight.blade(e)) blade(ps, c, m.rightArm, n * 2, 0.15F * thin * (1 + heat * 0.8F + zone), l.color(), seed + 70);
        if (f == Sorcerer.LEGS || f == Sorcerer.FULL) {
            limb(ps, c, m.rightLeg, 5F, 12, n, 0.24F * thin * (1 + (g.contains("r") ? heat : 0) * 0.75F + zone), l.color(), seed + 20);
            limb(ps, c, m.leftLeg, 5F, 12, n, 0.24F * thin * (1 + zone), l.color(), seed + 30);
        }
        if (f == Sorcerer.GUARD || f == Sorcerer.FULL) {
            boolean in = Poses.inside;
            if (!in) for (int i = 0; i < n + 2; i++) spot(ps, c, m.body, (i % 2 * 2 - 1) * 3.4F, 1.5F + i * 9F / (n + 1), 0, 0.34F * thin * (1 + zone + heat * 0.2F), l.color(), seed + 40 + i);
            if (f == Sorcerer.GUARD) {
                limb(ps, c, m.rightArm, 1, 9, n - 1, 0.20F, l.color(), seed + 50);
                limb(ps, c, m.leftArm, 1, 9, n - 1, 0.20F, l.color(), seed + 60);
            }
        }
    }

    private static void limb(PoseStack ps, VertexConsumer c, ModelPart p, float from, float to, int n, float size, int color, int seed) {
        for (int i = 0; i < n; i++) {
            float k = n == 1 ? 1 : i / (float) (n - 1);
            spot(ps, c, p, (i % 2 * 2 - 1) * 0.7F, Mth.lerp(k, from, to), 0, size * (0.72F + 0.5F * k), color, seed + i);
        }
    }

    /** What he holds takes the energy too, from the guard to the tip. */
    private static void blade(PoseStack ps, VertexConsumer c, ModelPart p, int n, float size, int color, int seed) {
        for (int i = 0; i < n; i++) {
            float k = 5 + i * 23F / (n - 1);
            spot(ps, c, p, -1, 10 + k * 0.5F, -k * 0.87F, size * (1.1F - 0.5F * i / n), color, seed + i);
        }
    }

    private static void spot(PoseStack ps, VertexConsumer c, ModelPart p, float x, float y, float z, float size, int color, int seed) {
        ps.pushPose();
        p.translateAndRotate(ps);
        if (y > Rig.bendy(p).cursed$joint()) Bend.follow(ps, p);
        ps.last().pose().transformPosition(x / 16, y / 16, z / 16, P);
        ps.popPose();
        if (Poses.inside) {                                                      // never across his own eyes
            size *= Mth.clamp((P.length() - 0.38F) / 0.6F, 0, 1);
            if (size < 0.01F) return;
        }
        tongue(c, P, UP, RIGHT, size, size * 2.5F, color, seed, 1);
    }

    /** One flame: its root a little below the place, its tip well above. */
    static void tongue(VertexConsumer c, Vector3f p, Vector3f up, Vector3f right, float w, float h, int color, int seed, float life) {
        int r = color >> 16 & 255, g = color >> 8 & 255, b = color & 255, a = (int) (255 * Mth.clamp(life, 0, 1));
        float lo = -0.27F * h, hi = 0.73F * h, s = Math.floorMod(seed, 97);
        c.addVertex(p.x - right.x * w + up.x * lo, p.y - right.y * w + up.y * lo, p.z - right.z * w + up.z * lo).setUv(s + 0.001F, 0).setColor(r, g, b, a);
        c.addVertex(p.x + right.x * w + up.x * lo, p.y + right.y * w + up.y * lo, p.z + right.z * w + up.z * lo).setUv(s + 0.999F, 0).setColor(r, g, b, a);
        c.addVertex(p.x + right.x * w + up.x * hi, p.y + right.y * w + up.y * hi, p.z + right.z * w + up.z * hi).setUv(s + 0.999F, 1).setColor(r, g, b, a);
        c.addVertex(p.x - right.x * w + up.x * hi, p.y - right.y * w + up.y * hi, p.z - right.z * w + up.z * hi).setUv(s + 0.001F, 1).setColor(r, g, b, a);
    }
}
