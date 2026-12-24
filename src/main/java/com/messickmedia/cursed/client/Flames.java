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
        float heat = Poses.heat(e.getId()), more = l.zone() ? 1.25F : 1;
        String g = Poses.glow(e.getId());
        int f = l.flow(), seed = e.getId() * 13 % 53;
        boolean blade = com.messickmedia.cursed.Fight.blade(e);
        if (f == Sorcerer.FULL && !Poses.inside) spot(ps, c, m.body, 6, 0.98F * more, 2.75F * more * (1 + heat * 0.12F), 0.36F, l.color(), seed);
        else if (f == Sorcerer.GUARD && !Poses.inside) spot(ps, c, m.body, 5, 0.74F * more, 1.75F * more, 0.36F, l.color(), seed);
        else if (f == Sorcerer.LEGS) {
            leg(ps, c, m.rightLeg, more * (1 + (g.contains("r") ? heat * 0.45F : 0)), l.color(), seed + 9);
            leg(ps, c, m.leftLeg, more, l.color(), seed + 18);
        } else {
            fist(ps, c, m.rightArm, more * (1 + (g.contains("R") ? heat * 0.45F : 0)), l.color(), seed + 27);
            fist(ps, c, m.leftArm, more * (1 + (g.contains("L") ? heat * 0.45F : 0)), l.color(), seed + 36);
        }
        if (blade && (f == Sorcerer.FISTS || f == Sorcerer.FULL)) blade(ps, c, m.rightArm, (0.46F + heat * 0.25F) * more, l.color(), seed + 45);
    }

    private static void fist(PoseStack ps, VertexConsumer c, ModelPart p, float k, int color, int seed) { spot(ps, c, p, 8.6F, 0.36F * k, 0.98F * k, 0.27F, color, seed); }
    private static void leg(PoseStack ps, VertexConsumer c, ModelPart p, float k, int color, int seed) { spot(ps, c, p, 9.2F, 0.35F * k, 1.02F * k, 0.27F, color, seed); }

    private static final Vector3f A = new Vector3f(), B = new Vector3f();

    /** What he holds takes the energy too: one sheet of fire from the guard to the tip. */
    private static void blade(PoseStack ps, VertexConsumer c, ModelPart p, float h, int color, int seed) {
        ps.pushPose();
        p.translateAndRotate(ps);
        Bend.follow(ps, p);
        ps.last().pose().transformPosition(-1 / 16F, 11.5F / 16, -3 / 16F, A);
        ps.last().pose().transformPosition(-1 / 16F, 25 / 16F, -26 / 16F, B);
        ps.popPose();
        if (Poses.inside && A.length() < 0.6F) return;
        Vector3f d = new Vector3f(B).sub(A), u = new Vector3f(UP).sub(new Vector3f(d).mul(UP.dot(d) / d.lengthSquared()));
        if (u.lengthSquared() < 0.05F) u.set(RIGHT);                         // held straight up: the fire stands off to the side
        u.normalize();
        P.set(A).lerp(B, 0.5F);
        float half = d.length() * 0.56F;
        tongue(c, P, u, d.normalize(), half, h, 0.12F, color, seed, 200, 1);
    }

    private static void spot(PoseStack ps, VertexConsumer c, ModelPart p, float y, float w, float h, float root, int color, int seed) {
        ps.pushPose();
        p.translateAndRotate(ps);
        if (y > Rig.bendy(p).cursed$joint()) Bend.follow(ps, p);
        ps.last().pose().transformPosition(0, y / 16, 0, P);
        ps.popPose();
        if (Poses.inside) {                                                      // never across his own eyes
            float k = 0.72F * Mth.clamp((P.length() - 0.38F) / 0.6F, 0, 1);
            if (k < 0.05F) return;
            w *= k;
            h *= k;
        }
        tongue(c, P, UP, RIGHT, w, h, root, color, seed, 0, 1);
    }

    /** One flame, w to each side and h high, with that share of it below the place it burns at. Kind: 0 a flame, 100 a burst, 200 along an edge. */
    static void tongue(VertexConsumer c, Vector3f p, Vector3f up, Vector3f right, float w, float h, float root, int color, int seed, int kind, float life) {
        int r = color >> 16 & 255, g = color >> 8 & 255, b = color & 255, a = (int) (255 * Mth.clamp(life, 0, 1));
        float lo = -root * h, hi = (1 - root) * h, s = Math.floorMod(seed, 97) + kind;
        c.addVertex(p.x - right.x * w + up.x * lo, p.y - right.y * w + up.y * lo, p.z - right.z * w + up.z * lo).setUv(s + 0.002F, 0).setColor(r, g, b, a);
        c.addVertex(p.x + right.x * w + up.x * lo, p.y + right.y * w + up.y * lo, p.z + right.z * w + up.z * lo).setUv(s + 0.998F, 0).setColor(r, g, b, a);
        c.addVertex(p.x + right.x * w + up.x * hi, p.y + right.y * w + up.y * hi, p.z + right.z * w + up.z * hi).setUv(s + 0.998F, 1).setColor(r, g, b, a);
        c.addVertex(p.x - right.x * w + up.x * hi, p.y - right.y * w + up.y * hi, p.z - right.z * w + up.z * hi).setUv(s + 0.002F, 1).setColor(r, g, b, a);
    }
}
