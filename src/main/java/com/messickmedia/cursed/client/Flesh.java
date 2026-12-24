package com.messickmedia.cursed.client;

import java.util.ArrayList;
import java.util.List;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;

import com.messickmedia.cursed.Net;
import com.messickmedia.cursed.curse.Remade;

/** Living shapes: limbs that taper and run into each other, worked out per pixel by flesh.fsh. Gathered while the world is drawn, drawn after it. */
final class Flesh {
    static ShaderInstance shader;
    static final List<Flesh> SHAPES = new ArrayList<>();
    private static final int MOST = 16, CROWD = 14;

    private final float[] limbs = new float[MOST * 8];
    private int n;
    final Vector4f flat = new Vector4f();
    private final Vector4f[] eyes = {new Vector4f(), new Vector4f()};
    private int looks;
    float melt = 0.15F, heat = 0.25F, bright = 1;
    int skin = 0xB8AEBE, soul = 0x7396FF;
    final Vector3f origin = new Vector3f();

    /** One limb, seen from the eye of whoever watches. */
    Flesh limb(Vector3f a, float ra, Vector3f b, float rb) {
        if (n >= MOST) return this;
        int i = n++ * 8;
        limbs[i] = a.x; limbs[i + 1] = a.y; limbs[i + 2] = a.z; limbs[i + 3] = ra;
        limbs[i + 4] = b.x; limbs[i + 5] = b.y; limbs[i + 6] = b.z; limbs[i + 7] = rb;
        return this;
    }

    Flesh eye(Vector3f at, float r) {
        if (looks < 2) eyes[looks++].set(at.x, at.y, at.z, r);
        return this;
    }

    static Flesh start(Vector3f origin, Vec3 world) {
        Flesh f = new Flesh();
        f.origin.set(origin);
        var l = Minecraft.getInstance().level;
        BlockPos b = BlockPos.containing(world);
        float sky = Math.max(0, l.getBrightness(LightLayer.SKY, b) - l.getSkyDarken()) / 15F, block = l.getBrightness(LightLayer.BLOCK, b) / 15F;
        f.bright = Fx.domainTime() > Fx.burst() ? 0.85F : 0.16F + 0.84F * Math.max(sky, block);
        return f;
    }

    void put() { if (n > 0) SHAPES.add(this); }

    static void pour(Matrix4f view, Matrix4f proj, float now) {
        if (SHAPES.isEmpty() || shader == null) return;
        SHAPES.sort(java.util.Comparator.comparingDouble(s -> s.origin.lengthSquared()));                // near ones first: what they hide is not worked out
        Matrix4f mat = new Matrix4f(proj).mul(view);
        RenderSystem.disableBlend();
        RenderSystem.enableDepthTest();
        RenderSystem.depthFunc(515);
        RenderSystem.depthMask(true);
        RenderSystem.disableCull();
        RenderSystem.setShader(() -> shader);
        shader.safeGetUniform("Mat").set(mat);
        shader.safeGetUniform("Time").set(now / 20F % 3600);
        shader.safeGetUniform("Steps").set(Settings.low() ? 26F : Settings.high() ? 60F : 42F);
        int drawn = 0;
        for (Flesh s : SHAPES) {
            if (++drawn > (Settings.low() ? 5 : CROWD)) break;
            s.draw();
        }
        RenderSystem.enableCull();
    }

    private void draw() {
        Vector3f lo = new Vector3f(1e9F), hi = new Vector3f(-1e9F);
        float fat = 0;
        for (int i = 0; i < n * 2; i++) {
            Vector3f p = new Vector3f(limbs[i * 4], limbs[i * 4 + 1], limbs[i * 4 + 2]);
            lo.min(p);
            hi.max(p);
        }
        Vector3f c = new Vector3f(lo).add(hi).mul(0.5F);
        for (int i = 0; i < n * 2; i++) fat = Math.max(fat, c.distance(limbs[i * 4], limbs[i * 4 + 1], limbs[i * 4 + 2]) + limbs[i * 4 + 3]);
        fat += melt * 0.3F;
        for (int i = 0; i < 8; i++) {
            Matrix4f m = new Matrix4f();
            m.set(limbs, i * 16);
            shader.safeGetUniform("S" + i).set(m);
        }
        shader.safeGetUniform("Ball").set(c.x, c.y, c.z, fat);
        shader.safeGetUniform("Flat").set(flat.x, flat.y, flat.z, flat.w);
        shader.safeGetUniform("Eye0").set(eyes[0].x, eyes[0].y, eyes[0].z, eyes[0].w);
        shader.safeGetUniform("Eye1").set(eyes[1].x, eyes[1].y, eyes[1].z, eyes[1].w);
        shader.safeGetUniform("Skin").set((skin >> 16 & 255) / 255F, (skin >> 8 & 255) / 255F, (skin & 255) / 255F);
        shader.safeGetUniform("Soul").set((soul >> 16 & 255) / 255F, (soul >> 8 & 255) / 255F, (soul & 255) / 255F);
        shader.safeGetUniform("Origin").set(origin.x, origin.y, origin.z);
        shader.safeGetUniform("Count").set((float) n);
        shader.safeGetUniform("Melt").set(melt);
        shader.safeGetUniform("Bright").set(bright);
        shader.safeGetUniform("Heat").set(heat);
        // a card just big enough to hold it, held at its middle; with the eye inside, one that fills the picture
        float d = c.length(), z = d > fat * 1.02F ? fat * d / Mth.sqrt(d * d - fat * fat) * 1.02F : 60;
        if (d <= fat * 1.02F) {
            c = new Vector3f(Minecraft.getInstance().gameRenderer.getMainCamera().getLookVector());
            d = 1;
            z = 6;
        }
        Vector3f f = new Vector3f(c).div(d), r = new Vector3f(f).cross(0, 1, 0);
        if (r.lengthSquared() < 1e-4F) r.set(1, 0, 0);
        r.normalize().mul(z);
        Vector3f u = new Vector3f(r).cross(f);
        BufferBuilder b = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION);
        b.addVertex(c.x - r.x - u.x, c.y - r.y - u.y, c.z - r.z - u.z);
        b.addVertex(c.x + r.x - u.x, c.y + r.y - u.y, c.z + r.z - u.z);
        b.addVertex(c.x + r.x + u.x, c.y + r.y + u.y, c.z + r.z + u.z);
        b.addVertex(c.x - r.x + u.x, c.y - r.y + u.y, c.z - r.z + u.z);
        BufferUploader.drawWithShader(b.buildOrThrow());
    }

    static float ss(float a, float b, float x) { return Pipeline.ss(a, b, x); }

    // ---------------------------------------------------------------- what he makes of others
    static final class Renderer extends EntityRenderer<Remade> {
        Renderer(EntityRendererProvider.Context c) {
            super(c);
            shadowRadius = 0.45F;
        }

        @Override public ResourceLocation getTextureLocation(Remade e) { return ResourceLocation.withDefaultNamespace("textures/misc/white.png"); }

        @Override
        public void render(Remade e, float yaw, float pt, PoseStack ps, MultiBufferSource b, int light) {
            super.render(e, yaw, pt, ps, b, light);
            if (!Flames.open) return;
            Vector3f at = ps.last().pose().transformPosition(new Vector3f());
            float t = e.tickCount + pt, grow = Mth.clamp((e.growth + pt) / 9F, 0.12F, 1), body = Mth.lerp(pt, e.yBodyRotO, e.yBodyRot), walk = e.walkAnimation.position(pt) * 1.15F, fast = Math.min(1, e.walkAnimation.speed(pt)), swing = (t - e.swingAt) / 9F, die = Mth.clamp((e.deathTime + pt * Math.min(1, e.deathTime)) / 16F, 0, 1);
            Flesh s = start(at, e.position());
            s.skin = switch (e.kind()) { case 0 -> 0xB9AEBC; case 1 -> 0x9DA3B4; default -> 0xC2A9AE; };
            s.heat = (e.kind() == 2 ? 0.55F : 0.2F) + (1 - grow) * 0.8F + die + (e.hurtTime > 0 ? 0.5F : 0);
            s.melt = e.kind() == 2 ? 0.20F : 0.15F;
            float size = (e.kind() == 2 ? 1.32F : 1) * (0.25F + 0.75F * grow) * (1 - die * 0.8F), hit = swing > 0 && swing < 1 ? Mth.sin(Mth.sqrt(swing) * Mth.PI) : 0, wind = swing > 0 && swing < 0.35F ? 1 - swing / 0.35F : 0;
            float yr = (float) Math.toRadians(-body), sn = Mth.sin(yr), cs = Mth.cos(yr), breath = Mth.sin(t * 0.14F) * 0.02F, sway = Mth.sin(walk) * fast, seed = e.getId() * 1.7F;
            java.util.function.Function<float[], Vector3f> v = q -> new Vector3f((q[0] * cs + q[2] * sn) * size, q[1] * size, (-q[0] * sn + q[2] * cs) * size).add(at);
            if (e.kind() == 2) tall(s, v, walk, fast, hit, wind, breath, t); else bent(s, v, e.kind(), walk, fast, sway, hit, wind, breath, t, seed);
            s.put();
        }

        private static float[] p(double x, double y, double z) { return new float[]{(float) x, (float) y, (float) z}; }

        /** Stooped, one arm far too long, the other hardly there. */
        private static void bent(Flesh s, java.util.function.Function<float[], Vector3f> v, int kind, float walk, float fast, float sway, float hit, float wind, float breath, float t, float seed) {
            float m = kind == 0 ? -1 : 1, bob = Math.abs(Mth.cos(walk)) * 0.05F * fast, up = 0.86F + bob, twitch = Mth.sin(t * 0.37F + seed) * 0.03F;
            Vector3f hip = v.apply(p(0, up, -0.02)), chest = v.apply(p(sway * 0.05, up + 0.42 + breath, 0.20 + hit * 0.12)), head = v.apply(p(m * 0.06 + twitch, up + 0.66 + breath, 0.50 + hit * 0.16));
            s.limb(hip, 0.19F, chest, 0.25F).limb(chest, 0.21F, head, 0.155F);
            for (int k = -1; k <= 1; k += 2) {
                float a = walk + (k > 0 ? Mth.PI : 0), step = Mth.sin(a) * 0.34F * fast, lift = Math.max(0, Mth.cos(a)) * 0.20F * fast;
                Vector3f knee = v.apply(p(k * 0.20, 0.48 + lift * 0.7, 0.16 + step * 0.6)), foot = v.apply(p(k * 0.20, 0.06 + lift, step));
                s.limb(v.apply(p(k * 0.12, up - 0.03, 0)), 0.13F, knee, 0.095F).limb(knee, 0.095F, foot, 0.075F);
            }
            // the long arm: hangs to the ground, comes down from above
            Vector3f sh = v.apply(p(m * 0.24, up + 0.46, 0.18)), el = v.apply(p(m * (0.55 - hit * 0.2), up + 0.10 + hit * 0.45 + wind * 0.5, 0.30 + hit * 0.40 - wind * 0.4)), wr = v.apply(p(m * (0.52 - hit * 0.35), 0.30 + hit * 0.35 + wind * 1.5, 0.48 - sway * 0.25 + hit * 0.95 - wind * 0.5)), cl = v.apply(p(m * (0.50 - hit * 0.40), 0.05 + hit * 0.18 + wind * 1.8, 0.66 - sway * 0.25 + hit * 1.25 - wind * 0.6));
            s.limb(sh, 0.12F, el, 0.10F).limb(el, 0.10F, wr, 0.09F).limb(wr, 0.10F, cl, 0.018F);
            Vector3f e2 = v.apply(p(-m * 0.44, up + 0.24, 0.12 + sway * 0.2)), w2 = v.apply(p(-m * 0.40, up - 0.02, 0.36 + sway * 0.25));
            s.limb(v.apply(p(-m * 0.22, up + 0.48, 0.16)), 0.09F, e2, 0.065F).limb(e2, 0.065F, w2, 0.035F);
            s.limb(chest, 0.10F, v.apply(p(-m * 0.05, up + 0.66, -0.08)), 0.02F);                      // something of the back it had
            s.limb(hip, 0.10F, v.apply(p(m * 0.03, up + 0.20, -0.26)), 0.02F);
            Vector3f f = v.apply(p(0, 0, 1)).sub(v.apply(p(0, 0, 0))).normalize(), r = v.apply(p(1, 0, 0)).sub(v.apply(p(0, 0, 0))).normalize();
            s.eye(new Vector3f(head).add(new Vector3f(f).mul(0.135F)).add(new Vector3f(r).mul(0.062F)).add(0, 0.03F, 0), 0.034F).eye(new Vector3f(head).add(new Vector3f(f).mul(0.140F)).add(new Vector3f(r).mul(-0.055F)).add(0, 0.045F, 0), 0.024F);
        }

        /** Two of them in one skin: broad, quick, four arms' worth of shoulder. */
        private static void tall(Flesh s, java.util.function.Function<float[], Vector3f> v, float walk, float fast, float hit, float wind, float breath, float t) {
            float bob = Math.abs(Mth.cos(walk)) * 0.06F * fast, up = 0.92F + bob, lean = 0.16F * fast + hit * 0.2F;
            Vector3f hip = v.apply(p(0, up, 0)), chest = v.apply(p(0, up + 0.52 + breath, 0.10 + lean)), head = v.apply(p(0.03, up + 0.88 + breath, 0.24 + lean * 1.4)), other = v.apply(p(-0.24, up + 0.74 + breath, 0.30 + lean * 1.2));
            s.limb(hip, 0.17F, chest, 0.31F).limb(chest, 0.22F, head, 0.15F).limb(chest, 0.20F, other, 0.11F);
            for (int k = -1; k <= 1; k += 2) {
                float a = walk + (k > 0 ? Mth.PI : 0), step = Mth.sin(a) * 0.46F * fast, lift = Math.max(0, Mth.cos(a)) * 0.26F * fast;
                Vector3f knee = v.apply(p(k * 0.21, 0.52 + lift * 0.7, 0.18 + step * 0.6)), foot = v.apply(p(k * 0.21, 0.07 + lift, step - 0.02));
                s.limb(v.apply(p(k * 0.13, up, 0)), 0.16F, knee, 0.11F).limb(knee, 0.11F, foot, 0.08F);
                float h = k > 0 ? hit : wind * 0.6F, w = k > 0 ? wind : 0;
                Vector3f sh = v.apply(p(k * 0.36, up + 0.60, 0.10 + lean)), el = v.apply(p(k * (0.60 - h * 0.15), up + 0.26 + h * 0.28, 0.02 + lean + h * 0.45 - w * 0.4 - Mth.sin(a) * 0.2 * fast)), fist = v.apply(p(k * (0.52 - h * 0.35), up - 0.02 + h * 0.55 + w * 0.3, 0.30 + lean + h * 0.95 - w * 0.5 - Mth.sin(a) * 0.3 * fast));
                s.limb(sh, 0.19F, el, 0.13F).limb(el, 0.13F, fist, 0.17F);
                s.limb(sh, 0.12F, v.apply(p(k * 0.56, up + 0.92, -0.10 + lean)), 0.015F);
            }
            Vector3f f = v.apply(p(0, 0, 1)).sub(v.apply(p(0, 0, 0))).normalize();
            s.eye(new Vector3f(head).add(new Vector3f(f).mul(0.185F)).add(0, 0.03F, 0), 0.042F).eye(new Vector3f(other).add(new Vector3f(f).mul(0.14F)).add(0, 0.02F, 0), 0.030F);
        }
    }

    // ---------------------------------------------------------------- his own body
    private static Vector3f on(PoseStack ps, ModelPart p, float x, float y, float z, boolean low) {
        ps.pushPose();
        p.translateAndRotate(ps);
        if (low) Bend.follow(ps, p);
        Vector3f q = ps.last().pose().transformPosition(x / 16F, y / 16F, z / 16F, new Vector3f());
        ps.popPose();
        return q;
    }

    private static Vector3f between(Vector3f a, Vector3f b, float k) { return new Vector3f(a).lerp(b, k); }

    /** The arm that is a blade, the hands that press souls together, and the shape he has when he is most himself. */
    static void himself(PoseStack ps, PlayerModel<AbstractClientPlayer> m, AbstractClientPlayer e, Net.Look l) {
        String move = Poses.TRACKS.get(e.getId()) instanceof Poses.Track k ? k.move : "";
        float t = Poses.progress(e.getId());
        if (l.form() && !Poses.inside) shell(ps, m, e);
        if (move.equals("armblade")) {
            float g = ss(1, 7, t) * (1 - ss(12, 18, t));
            if (g < 0.02F) return;
            Vector3f sh = on(ps, m.rightArm, -1, 1, 0, false), el = on(ps, m.rightArm, -1, 5, 0, true), ha = on(ps, m.rightArm, -1, 10, 0, true), d = new Vector3f(ha).sub(el).normalize(), out = on(ps, m.rightArm, -1, 10, 6, true).sub(ha).normalize();
            Flesh s = start(ha, e.position());
            s.heat = 0.35F + 0.5F * (1 - g);
            s.melt = 0.10F;
            float len = 3.5F * g;
            Vector3f[] p = new Vector3f[7];
            for (int i = 0; i < 7; i++) {                                                   // sweeps out along the forearm and hooks back at the end
                float k = i / 6F;
                p[i] = new Vector3f(ha).add(new Vector3f(d).mul(len * (k - 0.10F * k * k))).add(new Vector3f(out).mul(len * (0.10F * Mth.sin(k * Mth.PI) - 0.36F * k * k * k)));
            }
            float[] r = {0.13F, 0.15F, 0.22F, 0.24F, 0.20F, 0.12F, 0.008F};
            s.limb(new Vector3f(el), 0.15F, p[0], r[0]);
            for (int i = 0; i < 6; i++) s.limb(p[i], r[i] * (0.5F + 0.5F * g), p[i + 1], r[i + 1] * (0.5F + 0.5F * g));
            s.limb(p[1], 0.10F * g, new Vector3f(p[1]).add(new Vector3f(out).mul(0.42F * g)).add(new Vector3f(d).mul(-0.22F)), 0.008F).limb(p[2], 0.10F * g, new Vector3f(p[2]).add(new Vector3f(out).mul(0.46F * g)).add(new Vector3f(d).mul(-0.26F)), 0.008F);
            Vector3f thin = new Vector3f(d).cross(out).normalize();
            s.flat.set(thin.x, thin.y, thin.z, 2.6F);
            s.put();
        } else if (move.equals("reshape")) {
            float g = ss(1, 5, t) * (1 - ss(12, 20, t));
            if (g < 0.02F || Poses.inside) return;
            Vector3f c = on(ps, m.body, 0, 7, 0, false);
            Flesh s = start(c, e.position());
            s.heat = 0.7F;
            s.melt = 0.34F;
            for (int i = 0; i < 9; i++) {                                                       // for a moment he is only stuff
                float a = i * 2.4F + t * 0.16F, y = (i - 4) * 0.20F, w = 0.30F + 0.10F * Mth.sin(t * 0.7F + i * 1.9F);
                s.limb(new Vector3f(c).add(0, y * 0.7F, 0), 0.30F * g, new Vector3f(c).add(Mth.cos(a) * w * g, y * g, Mth.sin(a) * w * g), (0.20F + 0.06F * Mth.sin(t * 0.9F + i)) * g);
            }
            s.put();
        } else if (move.equals("fuse") || move.equals("repel") && t < 15) {
            float end = move.equals("fuse") ? 12 : 14, g = ss(1, end, t);
            if (t > end) return;
            Vector3f a = on(ps, m.rightArm, -1, 11, 0, true), b = on(ps, m.leftArm, 1, 11, 0, true), c = new Vector3f(a).add(b).mul(0.5F).add(e.getViewVector(1).toVector3f().mul(0.22F));
            Flesh s = start(c, e.position());
            s.heat = 0.5F + 0.6F * g;
            s.melt = 0.14F;
            float z = 0.10F + (move.equals("repel") ? 0.22F : 0.14F) * g;
            for (int i = 0; i < 6; i++) {
                float q = i * 1.05F + t * (0.25F + 0.5F * g), w = z * (0.9F + 0.35F * Mth.sin(t * 1.3F + i * 2));
                s.limb(new Vector3f(c), z * 0.8F, new Vector3f(c).add(Mth.cos(q) * w, Mth.sin(q * 1.3F) * w, Mth.sin(q) * w), z * 0.42F);
            }
            s.eye(new Vector3f(c).add(new Vector3f(c).normalize().mul(-z * 0.95F)), z * 0.20F);
            if (move.equals("fuse")) s.limb(between(a, c, 0.2F), 0.06F, new Vector3f(c), 0.05F).limb(between(b, c, 0.2F), 0.06F, new Vector3f(c), 0.05F);
            s.put();
        }
    }

    /** Plates and spurs grown over him: shoulders, forearms, a spine that goes on. */
    private static void shell(PoseStack ps, PlayerModel<AbstractClientPlayer> m, AbstractClientPlayer e) {
        float t = Fx.now();
        Vector3f at = on(ps, m.body, 0, 6, 0, false);
        Flesh s = start(at, e.position());
        s.skin = 0x8E93A8;
        s.heat = 0.5F + 0.15F * Mth.sin(t * 0.2F);
        s.melt = 0.13F;
        s.limb(on(ps, m.body, -2.6F, 3, -1.2F, false), 0.20F, on(ps, m.body, 2.6F, 3, -1.2F, false), 0.20F);               // chest
        s.limb(on(ps, m.body, 0, 5, -1, false), 0.21F, on(ps, m.body, 0, 11, -0.4F, false), 0.15F);
        s.limb(on(ps, m.body, 0, 2, 2, false), 0.15F, on(ps, m.body, 0, 11, 2, false), 0.11F);
        for (int k = -1; k <= 1; k += 2) {
            ModelPart arm = k < 0 ? m.rightArm : m.leftArm;
            Vector3f sh = on(ps, arm, k, 0, 0, false), el = on(ps, arm, k * 1.2F, 5, 1.4F, true), ha = on(ps, arm, k, 9.6F, 0, true);
            s.limb(sh, 0.21F, on(ps, arm, k * 3.6F, -5.4F, 1.5F, false), 0.012F);                                             // spur of the shoulder
            s.limb(sh, 0.19F, on(ps, arm, k, 4, 0, false), 0.165F).limb(on(ps, arm, k, 5.4F, 0, true), 0.165F, ha, 0.135F);
            s.limb(el, 0.13F, on(ps, arm, k * 2.2F, 1.0F, 9.5F, true), 0.008F);                                                // the blade at the elbow
        }
        Vector3f a = on(ps, m.body, 0, 11, 2.2F, false), b = on(ps, m.body, Mth.sin(t * 0.13F) * 3, 17, 8, false), c = on(ps, m.body, Mth.sin(t * 0.13F - 0.8F) * 7, 19, 15, false), d = on(ps, m.body, Mth.sin(t * 0.13F - 1.6F) * 11, 16, 21, false);
        s.limb(a, 0.13F, b, 0.10F).limb(b, 0.10F, c, 0.065F).limb(c, 0.065F, d, 0.008F);
        s.put();
    }

    // ---------------------------------------------------------------- Body Repel
    /** A river of them, thrown out of his hands: swelling, twisting, faces at the front. */
    static void rivers(Vec3 cam, float now) {
        for (Fx.River q : Fx.RIVERS) {
            float t = now - q.start(), out = 1 - (float) Math.pow(1 - Mth.clamp(t / 8, 0, 1), 2), gone = ss(q.life() - 12, q.life(), t);
            if (t < 0 || gone >= 1) continue;
            Vec3 dir = Vec3.directionFromRotation(q.pitch(), q.yaw()), at = q.at().subtract(cam);
            Vector3f d = dir.toVector3f(), r = new Vector3f(d).cross(0, 1, 0);
            if (r.lengthSquared() < 1e-3F) r.set(1, 0, 0);
            r.normalize();
            Vector3f u = new Vector3f(r).cross(d);
            float len = q.len() * out;
            Flesh trunk = start(at.toVector3f(), q.at().add(dir.scale(2))), heads = start(at.add(dir.scale(len)).toVector3f(), q.at().add(dir.scale(Math.max(0, len - 1))));
            trunk.melt = heads.melt = 0.55F;
            trunk.heat = 0.55F + 0.5F * gone;
            heads.heat = 0.65F + 0.6F * gone;
            trunk.skin = heads.skin = 0xBBA9B4;
            int k = 8;
            Vector3f[] p = new Vector3f[k + 1];
            float[] w = new float[k + 1];
            for (int i = 0; i <= k; i++) {
                float f = i / (float) k, b = Mth.sin(f * Mth.PI) * 0.75F;
                p[i] = at.toVector3f().add(new Vector3f(d).mul(len * f)).add(new Vector3f(r).mul(Mth.sin(f * 7 + now * 0.22F) * 0.42F * b)).add(new Vector3f(u).mul(Mth.cos(f * 6 - now * 0.19F) * 0.34F * b));
                w[i] = (0.16F + 1.02F * (float) Math.pow(f, 0.65)) * (0.35F + 0.65F * out) * (1 - gone) * (1 + 0.10F * Mth.sin(now * 0.9F + i * 1.7F));
            }
            for (int i = 0; i < k; i++) trunk.limb(p[i], w[i], p[i + 1], w[i + 1]);
            for (int i = 0; i < 7; i++) {                                                        // arms and backs of the ones on the outside
                int j = 1 + i;
                float a = i * 2.3F + now * 0.10F;
                Vector3f o = new Vector3f(r).mul(Mth.cos(a)).add(new Vector3f(u).mul(Mth.sin(a)));
                trunk.limb(p[j], w[j] * 0.7F, new Vector3f(p[j]).add(new Vector3f(o).mul(w[j] * 1.45F)).add(new Vector3f(d).mul(w[j] * 0.9F)), w[j] * 0.20F);
            }
            trunk.put();
            Vector3f e = p[k];
            heads.limb(p[k - 1], w[k - 1], e, w[k]);
            for (int i = 0; i < 6; i++) {
                float a = i * 1.05F + 0.3F, z = w[k] * (i % 2 == 0 ? 0.62F : 0.44F), s = w[k] * (0.75F + 0.12F * Mth.sin(now * 0.5F + i));
                Vector3f o = new Vector3f(r).mul(Mth.cos(a)).add(new Vector3f(u).mul(Mth.sin(a))), h = new Vector3f(e).add(new Vector3f(o).mul(s)).add(new Vector3f(d).mul(w[k] * (0.55F + 0.25F * (i % 3))));
                heads.limb(e, w[k] * 0.55F, h, z);
                if (i < 2) heads.eye(new Vector3f(h).add(new Vector3f(d).mul(z * 0.72F)).add(new Vector3f(o).mul(z * 0.45F)), z * 0.26F);
            }
            heads.put();
        }
    }
}
