package com.messickmedia.cursed.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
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

    private record Tongue(Vector3f p, Vector3f up, Vector3f right, float w, float h, float root, int color, int seed, int kind) {}

    /** Burning this frame. Collected while the world is drawn, drawn when it is done, so clouds and water stay behind. */
    private static final java.util.List<Tongue> LIT = new java.util.ArrayList<>();
    static boolean open;

    static boolean any() { return !LIT.isEmpty(); }

    static void begin() {
        LIT.clear();
        HELD.clear();
        Flesh.SHAPES.clear();
        open = true;
    }

    static void pour(VertexConsumer c) {
        LIT.sort(java.util.Comparator.comparingDouble(t -> -t.p.lengthSquared()));
        for (Tongue t : LIT) tongue(c, t.p, t.up, t.right, t.w, t.h, t.root, t.color, t.seed, t.kind, 1);
    }

    static void end() {
        LIT.clear();
        HELD.clear();
        open = false;
    }

    Flames(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> r) { super(r); }

    private static final Vector3f UP = new Vector3f(), RIGHT = new Vector3f(), P = new Vector3f();

    @Override
    public void render(PoseStack ps, MultiBufferSource b, int light, AbstractClientPlayer e, float swing, float amount, float pt, float age, float yaw, float pitch) {
        if (!open || e.isInvisible() || !(Fx.LOOKS.get(e.getId()) instanceof Net.Look l) || shader == null) return;
        boolean bow = Poses.doing(e.getId(), "arrow") && Poses.progress(e.getId()) < 28.4F;
        hands(ps, e);
        Flesh.himself(ps, getParentModel(), e, l);
        if (l.flow() == Sorcerer.OFF && !bow && !l.jackpot() || Fx.cutIn() && Fx.caster == e.getId()) return;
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
        float heat = Poses.heat(e.getId()), more = l.jackpot() ? 1.32F : l.zone() ? 1.25F : 1;
        kind = l.rough() ? 300 : 0;
        String g = Poses.glow(e.getId());
        if (bow) {
            bow(ps, m, Poses.progress(e.getId()));
            return;
        }
        int f = l.jackpot() ? Sorcerer.FULL : l.flow(), seed = e.getId() * 13 % 53;
        boolean blade = com.messickmedia.cursed.Fight.blade(e);
        if (f == Sorcerer.FULL && !Poses.inside) spot(ps, m.body, 6, 0.98F * more, 2.75F * more * (1 + heat * 0.12F), 0.36F, l.color(), seed);
        else if (f == Sorcerer.GUARD && !Poses.inside) spot(ps, m.body, 5, 0.74F * more, 1.75F * more, 0.36F, l.color(), seed);
        else if (f == Sorcerer.LEGS) {
            leg(ps, m.rightLeg, more * (1 + (g.contains("r") ? heat * 0.45F : 0)), l.color(), seed + 9);
            leg(ps, m.leftLeg, more, l.color(), seed + 18);
        } else {
            fist(ps, m.rightArm, more * (1 + (g.contains("R") ? heat * 0.45F : 0)), l.color(), seed + 27);
            fist(ps, m.leftArm, more * (1 + (g.contains("L") ? heat * 0.45F : 0)), l.color(), seed + 36);
        }
        if (blade && (f == Sorcerer.FISTS || f == Sorcerer.FULL)) blade(ps, m.rightArm, (0.46F + heat * 0.25F) * more, l.color(), seed + 45);
    }

    record Held(Vector3f at, int kind, float size) {}

    /** What Limitless shapes between his hands before it is let go. */
    static final java.util.List<Held> HELD = new java.util.ArrayList<>();

    private static Vector3f palm(PoseStack ps, ModelPart p, float side, float out) {
        ps.pushPose();
        p.translateAndRotate(ps);
        Bend.follow(ps, p);
        Vector3f q = ps.last().pose().transformPosition(side / 16F, out / 16F, 0, new Vector3f());
        ps.popPose();
        return q;
    }

    private void hands(PoseStack ps, AbstractClientPlayer e) {
        if (!(Poses.TRACKS.get(e.getId()) instanceof Poses.Track k) || k.clip == null) return;
        float t = Poses.progress(e.getId());
        PlayerModel<AbstractClientPlayer> m = getParentModel();
        switch (k.move) {
            case "red", "redfast" -> {
                float go = k.move.equals("red") ? 10 : 5;
                if (t < go) held(palm(ps, m.rightArm, -1, 14), 1, 0.05F + 0.13F * t / go);
            }
            case "blue" -> { if (t < 5) held(palm(ps, m.rightArm, -1, 13), 0, 0.04F + 0.12F * t / 5); }
            case "bluefist" -> { if (t < 13) held(palm(ps, m.rightArm, -1, 12), 0, Mth.clamp(t / 4, 0, 1) * 0.16F * Mth.clamp((13 - t) / 3, 0, 1)); }
            case "maxblue" -> { if (t < 8) held(palm(ps, m.rightArm, -1, 14), 0, 0.05F + 0.28F * t / 8); }
            case "purple" -> meet(ps, m, e, t, 3, 22, 33, 0.21F, 0.62F);
            case "purplefull" -> meet(ps, m, e, t, 6, 50, 76, 0.30F, 1.25F);
            default -> {}
        }
    }

    /** Blue in the left hand, Red in the right, and then only one of them, that is neither. */
    private static void meet(PoseStack ps, PlayerModel<?> m, AbstractClientPlayer e, float t, float from, float join, float go, float size, float most) {
        if (t < from || t > go) return;
        Vector3f l = palm(ps, m.leftArm, 1, 13), r = palm(ps, m.rightArm, -1, 13), c = new Vector3f(l).add(r).mul(0.5F);
        float grow = Pipeline.ss(from, from + 8, t);
        if (t < join) {
            held(l, 0, size * grow);
            held(r, 1, size * grow);
            return;
        }
        float k = Pipeline.ss(join, go, t), z = Mth.lerp(k, size * 1.1F, most);
        Vector3f f = e.getViewVector(1).toVector3f();
        held(c.add(f.mul(z * 0.9F + 0.1F)), 2, z * (1 + 0.05F * Mth.sin(t * 2.4F)));
    }

    private static void held(Vector3f at, int kind, float size) { if (size > 0.01F) HELD.add(new Held(at, kind, Poses.inside ? size * 0.8F : size)); }

    /** What his energy is like at the edge. */
    private static int kind;

    private static void fist(PoseStack ps, ModelPart p, float k, int color, int seed) { spot(ps, p, 8.6F, 0.36F * k, 0.98F * k, 0.27F, color, seed); }
    private static void leg(PoseStack ps, ModelPart p, float k, int color, int seed) { spot(ps, p, 9.2F, 0.35F * k, 1.02F * k, 0.27F, color, seed); }

    private static final Vector3f A = new Vector3f(), B = new Vector3f();

    /** Fire pulled out between his hands until it is an arrow. */
    private static void bow(PoseStack ps, PlayerModel<?> m, float t) {
        float k = Mth.clamp((t - 3) / 18, 0, 1);
        if (k <= 0) return;
        ps.pushPose();
        m.rightArm.translateAndRotate(ps);
        Bend.follow(ps, m.rightArm);
        ps.last().pose().transformPosition(-1 / 16F, 10 / 16F, 0, A);
        ps.popPose();
        ps.pushPose();
        m.leftArm.translateAndRotate(ps);
        Bend.follow(ps, m.leftArm);
        ps.last().pose().transformPosition(1 / 16F, 11 / 16F, 0, B);
        ps.popPose();
        Vector3f d = new Vector3f(B).sub(A);
        float l = d.length();
        if (l < 0.05F) return;
        d.div(l);
        Vector3f tip = new Vector3f(B).add(new Vector3f(d).mul(0.75F * k)), side = new Vector3f(d).cross(new Vector3f(P.set(B)).normalize());
        if (side.lengthSquared() < 0.0004F) side.set(RIGHT);
        side.normalize();
        LIT.add(new Tongue(tip, new Vector3f(d).negate(), side, 0.30F + 0.22F * k, (l + 1.3F) * (0.7F + 0.5F * k), 0.05F, com.messickmedia.cursed.Shrine.FIRE, 7, 0));
        LIT.add(new Tongue(new Vector3f(tip), new Vector3f(d).negate(), side, 0.13F + 0.10F * k, (l + 0.5F) * (0.6F + 0.4F * k), 0.04F, 0xFFE08A, 21, 0));
        LIT.add(new Tongue(new Vector3f(B), new Vector3f(UP), new Vector3f(RIGHT), 0.42F * k, 1.15F * k, 0.3F, com.messickmedia.cursed.Shrine.FIRE, 30, 0));
        LIT.add(new Tongue(new Vector3f(A), new Vector3f(UP), new Vector3f(RIGHT), 0.34F * k, 0.9F * k, 0.3F, com.messickmedia.cursed.Shrine.FIRE, 44, 0));
    }

    /** What he holds takes the energy too: one sheet of fire from the guard to the tip. */
    private static void blade(PoseStack ps, ModelPart p, float h, int color, int seed) {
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
        LIT.add(new Tongue(new Vector3f(P), u, d.normalize(), half, h, 0.12F, color, seed, 200));
    }

    private static void spot(PoseStack ps, ModelPart p, float y, float w, float h, float root, int color, int seed) {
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
        LIT.add(new Tongue(new Vector3f(P), new Vector3f(UP), new Vector3f(RIGHT), w, h, root, color, seed, kind));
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
