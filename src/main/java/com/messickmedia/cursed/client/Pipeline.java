package com.messickmedia.cursed.client;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Matrix4fStack;
import org.joml.Vector3f;

import com.messickmedia.cursed.Limitless;
import com.messickmedia.cursed.Shrine;

/** Draws what hits leave in the air, then treats the picture. Nothing runs while nothing is happening. */
final class Pipeline {
    private Pipeline() {}

    static ShaderInstance domain, thing, blade, bright, blur, grade, orb;
    private static TextureTarget copy, a1, a2, b1, b2, deep;
    private static TextureTarget ground, seen, mirror;                       // only there while a domain is open
    private static int w, h, dw, dh;

    /** For measuring: nothing of this is drawn. */
    static boolean off;
    private static int noise = -1;

    /** One small picture of soft noise that all the shaders read. Green is red again, moved, so two slices come in one look. */
    private static void noise() {
        if (noise < 0) {
            var r = new java.util.Random(11);
            byte[] v = new byte[65536];
            r.nextBytes(v);
            var img = new com.mojang.blaze3d.platform.NativeImage(256, 256, false);
            for (int y = 0; y < 256; y++) for (int x = 0; x < 256; x++) img.setPixelRGBA(x, y, 0xFF000000 | (v[(y + 17 & 255) * 256 + (x + 37 & 255)] & 255) << 8 | v[y * 256 + x] & 255);
            var t = new net.minecraft.client.renderer.texture.DynamicTexture(img);
            t.setFilter(true, false);
            t.bind();
            GlStateManager._texParameter(3553, 10242, 10497);
            GlStateManager._texParameter(3553, 10243, 10497);
            noise = t.getId();
        }
        RenderSystem.setShaderTexture(5, noise);
    }

    private static void size(RenderTarget main) {
        if (copy != null && w == main.width && h == main.height) return;
        if (copy != null) for (TextureTarget t : new TextureTarget[]{copy, a1, a2, b1, b2}) t.destroyBuffers();
        if (deep != null) deep.destroyBuffers();
        deep = null;
        w = main.width;
        h = main.height;
        copy = target(w, h, false);
        a1 = target(w / 4, h / 4, false);
        a2 = target(w / 4, h / 4, false);
        b1 = target(w / 12, h / 12, false);
        b2 = target(w / 12, h / 12, false);
    }

    private static TextureTarget small;

    private static TextureTarget target(int w, int h, boolean depth) {
        TextureTarget t = new TextureTarget(Math.max(2, w), Math.max(2, h), depth, Minecraft.ON_OSX);
        t.setFilterMode(9729);
        t.setClearColor(0, 0, 0, 0);
        return t;
    }

    private static void copyColor(RenderTarget from, RenderTarget to) {
        GlStateManager._glBindFramebuffer(36008, from.frameBufferId);
        GlStateManager._glBindFramebuffer(36009, to.frameBufferId);
        GlStateManager._glBlitFrameBuffer(0, 0, from.width, from.height, 0, 0, to.width, to.height, 16384, 9728);
        GlStateManager._glBindFramebuffer(36160, 0);
    }

    private static void full(ShaderInstance s) {
        RenderSystem.setShader(() -> s);
        BufferBuilder b = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX);
        b.addVertex(-1, -1, 0).setUv(0, 0);
        b.addVertex(1, -1, 0).setUv(1, 0);
        b.addVertex(1, 1, 0).setUv(1, 1);
        b.addVertex(-1, 1, 0).setUv(0, 1);
        BufferUploader.drawWithShader(b.buildOrThrow());
    }

    private static boolean warm;

    /** Everything the driver would otherwise put together in the middle of the first fight. */
    static void warm() {
        if (warm || domain == null || Minecraft.getInstance().player == null) return;
        warm = true;
        noise();
        Settings.look();
        TextureTarget t = target(4, 4, true);
        t.bindWrite(true);
        RenderSystem.disableDepthTest();
        RenderSystem.disableBlend();
        for (ShaderInstance s : new ShaderInstance[]{domain, bright, blur, grade}) if (s != null) full(s);
        RenderSystem.enableDepthTest();
        t.destroyBuffers();
        Minecraft.getInstance().getMainRenderTarget().bindWrite(true);
    }

    static float ss(float a, float b, float x) {
        x = Mth.clamp((x - a) / (b - a), 0, 1);
        return x * x * (3 - 2 * x);
    }

    static float radius(float t) {
        if (t < Fx.burst()) return 0;
        if (t > Fx.fade()) return 200 * (1 - ss(Fx.fade() + 4, Fx.end() - 1, t));
        float k = Mth.clamp((t - Fx.burst()) / (Fx.gamble ? 10F : 24F), 0, 1);
        return 0.6F + (float) Math.pow(k, 2.5) * 200;
    }

    /** From outside, Unlimited Void is a black sphere and nothing more. */
    private static boolean outside() {
        if (!Fx.closed() || Fx.domainTime() < 0 || Fx.mine()) return false;
        return Fx.centre.distanceTo(Minecraft.getInstance().gameRenderer.getMainCamera().getPosition()) > 17.5;
    }

    private static boolean realm() { return !outside() && Fx.domainTime() >= 0 && !Settings.pack() && domain != null && Fx.centre.distanceTo(Minecraft.getInstance().gameRenderer.getMainCamera().getPosition()) < 100; }

    /** Remembers where the ground was before anything living is drawn, so the flood takes the one and spares the other. */
    static void ground() {
        warm();
        if (!realm()) {
            if (ground != null) for (TextureTarget t : new TextureTarget[]{ground, seen, mirror}) t.destroyBuffers();
            ground = seen = mirror = null;
            if (small != null) small.destroyBuffers();
            small = null;
            return;
        }
        RenderTarget main = Minecraft.getInstance().getMainRenderTarget();
        if (ground != null && (dw != main.width || dh != main.height)) {
            for (TextureTarget t : new TextureTarget[]{ground, seen, mirror}) t.destroyBuffers();
            ground = null;
        }
        if (ground == null) {
            dw = main.width;
            dh = main.height;
            ground = target(dw, dh, true);
            seen = target(dw, dh, true);
            mirror = target(dw / 2, dh / 2, true);
        }
        ground.copyDepthFrom(main);
        main.bindWrite(true);
    }

    static void render(Matrix4f view, Matrix4f proj, Camera camera) {
        if (!Fx.active() && !Flames.any() && Flames.HELD.isEmpty() || blade == null || grade == null || off) return;
        noise();
        Settings.pace();
        RenderTarget main = Minecraft.getInstance().getMainRenderTarget();
        float now = Fx.now();
        Vec3 cam = camera.getPosition();
        Matrix4fStack stack = RenderSystem.getModelViewStack();
        stack.pushMatrix();
        stack.identity();
        RenderSystem.applyModelViewMatrix();
        main.bindWrite(true);
        float t = Fx.domainTime(), time = now / 20F;
        boolean realm = realm() && ground != null, cut = Fx.cutIn() && realm;
        float r = realm ? radius(t) : 0;
        Minecraft mc = Minecraft.getInstance();
        RenderSystem.disableBlend();
        if (t >= 0 && (realm || !Fx.closed())) {
            Temple.load();
            Vector3f fwd = Vec3.directionFromRotation(0, Fx.yaw).toVector3f();
            Vector3f origin = new Vector3f((float) (Fx.centre.x - cam.x) + fwd.x * Temple.AWAY, (float) (Fx.centre.y - cam.y), (float) (Fx.centre.z - cam.z) + fwd.z * Temple.AWAY);
            thing.safeGetUniform("Time").set(time);
            if (!realm) {                                                    // no full-screen work: the building alone, standing in the world
                RenderSystem.enableDepthTest();
                RenderSystem.depthFunc(515);
                RenderSystem.depthMask(true);
                if (t > Shrine.RISE) Temple.draw(view, proj, thing, origin, Fx.yaw, t, false, 1);
            } else {
            boolean shrine = !Fx.closed() && r > 30 && t > Shrine.RISE;
            mirror.clear(Minecraft.ON_OSX);
            if (shrine) {
                mirror.bindWrite(true);
                RenderSystem.enableDepthTest();
                RenderSystem.depthFunc(515);
                RenderSystem.depthMask(true);
                Temple.draw(view, proj, thing, origin, Fx.yaw, t, true, 1);
            }
            copyColor(main, seen);
            seen.copyDepthFrom(main);
            main.bindWrite(true);
            Matrix4f mat = new Matrix4f(proj).mul(view);
            domain.safeGetUniform("Mat").set(mat);
            domain.safeGetUniform("InvMat").set(new Matrix4f(mat).invert());
            domain.safeGetUniform("Cam").set((float) (cam.x - Fx.centre.x), (float) (cam.y - Fx.centre.y), (float) (cam.z - Fx.centre.z));
            domain.safeGetUniform("Fwd").set(fwd.x, fwd.z);
            domain.safeGetUniform("Rad").set(r);
            domain.safeGetUniform("Kind").set(Fx.flowers ? 7F : Fx.swords ? 6F : Fx.garden ? 5F : Fx.beach ? 4F : Fx.palms ? 3F : Fx.gamble ? 2F : Fx.hollow ? 1F : 0F);
            if (Fx.gamble) {
                float pt = mc.getTimer().getGameTimeDeltaPartialTick(false);
                Vec3 lamp = Fx.lamp();
                float[] at = new float[3], fast = new float[3];
                for (int i = 0; i < 3; i++) {
                    at[i] = Mth.lerp(pt, Fx.SPINO[i], Fx.SPIN[i]) % 7;
                    fast[i] = Math.min(1.1F, Math.abs(Fx.SPIN[i] - Fx.SPINO[i]) * 1.5F);
                }
                domain.safeGetUniform("Reels").set(at[0], at[1], at[2]);
                domain.safeGetUniform("Blur").set(fast[0], fast[1], fast[2]);
                domain.safeGetUniform("Lamp").set((float) lamp.x, (float) lamp.y, (float) lamp.z);
                domain.safeGetUniform("Heat").set(Mth.lerp(pt, Fx.heatO, Fx.heat));
                domain.safeGetUniform("Race").set(Fx.race());
                domain.safeGetUniform("Scene").set(Fx.reel == null ? 0F : (float) Fx.reel.scene());
            }
            domain.safeGetUniform("Time").set(time);
            domain.safeGetUniform("Wake").set(Fx.palms ? ss(Fx.burst(), com.messickmedia.cursed.Idle.P_HUSH, t) : Mth.clamp((t - Shrine.RISE - 10) / 60F, 0, 1));
            float ci = cut ? ss(0, 3, t) : 0, orb = cut ? ss(12, 28, t) * (t > 34 ? 1 - 0.86F * ss(34, 45, t) : 1) : 0;
            var p = mc.player.getPosition(mc.getTimer().getGameTimeDeltaPartialTick(false));
            domain.safeGetUniform("CutIn").set(ci);
            domain.safeGetUniform("Orb").set(orb * (1 + 0.05F * Mth.sin(now * 2.2F)));
            domain.safeGetUniform("Eyes").set(cut ? ss(9, 12, t) * (1 - ss(31, 35, t)) : 0);
            domain.safeGetUniform("Caster").set((float) (p.x - cam.x), (float) (p.y - cam.y), (float) (p.z - cam.z));
            domain.safeGetUniform("Look").set(fwd.x, 0, fwd.z);
            RenderSystem.setShaderTexture(0, seen.getColorTextureId());
            RenderSystem.setShaderTexture(1, seen.getDepthTextureId());
            RenderSystem.setShaderTexture(2, mirror.getColorTextureId());
            RenderSystem.setShaderTexture(3, ground.getDepthTextureId());
            int less = r < 0.02F ? 1 : Settings.high() ? 1 : Settings.low() ? 3 : 2;                    // the place itself is the dear part: draw it small, then look it up
            if (less > 1) {
                if (small != null && (small.width != Math.max(2, dw / less) || small.height != Math.max(2, dh / less))) {
                    small.destroyBuffers();
                    small = null;
                }
                if (small == null) small = target(dw / less, dh / less, false);
                domain.safeGetUniform("Small").set(1F);
                small.bindWrite(true);
                RenderSystem.disableDepthTest();
                RenderSystem.depthMask(false);
                full(domain);
                main.bindWrite(true);
                RenderSystem.setShaderTexture(4, small.getColorTextureId());
            }
            domain.safeGetUniform("Small").set(less > 1 ? 2F : 0F);
            RenderSystem.enableDepthTest();
            RenderSystem.depthFunc(519);
            RenderSystem.depthMask(true);
            full(domain);
            RenderSystem.depthFunc(515);
            if (shrine) Temple.draw(view, proj, thing, origin, Fx.yaw, t, false, 1);
            }
        }
        main.bindWrite(true);
        if (!cut) {
            cubes(view, proj, cam, now, r);
            if (Flames.any() && Flames.shader != null) {
            RenderSystem.enableBlend();
            RenderSystem.blendFuncSeparate(1, 771, 1, 771);
            RenderSystem.enableDepthTest();
            RenderSystem.depthMask(false);
            RenderSystem.disableCull();
            BufferBuilder b = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
            Flames.pour(b);
            draw(b.build(), view, proj, Flames.shader);
        }
            blades(view, proj, camera, cam, now);
            orbs(main, view, proj, camera, cam, now);
        }
        boolean frame = now < Fx.frameUntil;
        if (!Settings.low() && !Settings.pack() && (frame || realm || Fx.kick > 0.06F || Settings.high() && (!Fx.ORBS.isEmpty() || !Flames.HELD.isEmpty()))) post(main, now, frame, t, cut, realm);
        stack.popMatrix();
        RenderSystem.applyModelViewMatrix();
        RenderSystem.depthMask(true);
        RenderSystem.enableDepthTest();
        RenderSystem.depthFunc(515);
        RenderSystem.disableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.enableCull();
        main.bindWrite(true);
    }

    private static void draw(MeshData mesh, Matrix4f view, Matrix4f proj, ShaderInstance s) {
        if (mesh == null) return;
        Matrix4f old = new Matrix4f(RenderSystem.getProjectionMatrix());
        var sort = RenderSystem.getVertexSorting();
        RenderSystem.setProjectionMatrix(proj, sort);
        Matrix4fStack st = RenderSystem.getModelViewStack();
        st.pushMatrix();
        st.set(view);
        RenderSystem.applyModelViewMatrix();
        RenderSystem.setShader(() -> s);
        BufferUploader.drawWithShader(mesh);
        st.popMatrix();
        RenderSystem.applyModelViewMatrix();
        RenderSystem.setProjectionMatrix(old, sort);
    }

    /** Chunks of ground: thrown, tumbling, bouncing once. */
    private static void cubes(Matrix4f view, Matrix4f proj, Vec3 cam, float now, float r) {
        if (Fx.CUBES.isEmpty() && Fx.CHAINS.isEmpty() && Fx.DOORS.isEmpty()) return;
        RenderSystem.enableDepthTest();
        RenderSystem.depthMask(true);
        RenderSystem.disableCull();
        thing.safeGetUniform("Mode").set(r > 12 && !Fx.closed() ? 3F : 2F);
        thing.safeGetUniform("Origin").set(0F, 0F, 0F);
        BufferBuilder b = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR_NORMAL);
        for (Fx.Cube c : Fx.CUBES) {
            float q = now - c.start();
            if (q < 0) continue;
            double y = c.at().y + c.v().y * q - 0.034 * q * q, fl = c.floor() + c.size() * 0.4;
            float drag = (float) ((1 - Math.exp(-q * 0.06)) / 0.06);
            if (y < fl) {
                double hit = (c.v().y + Math.sqrt(c.v().y * c.v().y + 0.136 * (c.at().y - fl + 0.001))) / 0.068, s = q - hit;
                y = fl + Math.max(0, c.v().y * 0.32 * s - 0.034 * s * s);
                drag = (float) ((1 - Math.exp(-(hit + Math.min(s, 5) * 0.4) * 0.06)) / 0.06);
            }
            float k = c.size() / 2 * Mth.clamp((c.life() - q) / 6F, 0, 1);
            float spin = (float) Math.toRadians(c.spin() * Math.min(q, 16));
            Matrix3f m = new Matrix3f().rotateXYZ(spin, spin * 0.7F, spin * 0.4F);
            int col = c.color();
            box(b, m, (float) (c.at().x + c.v().x * drag - cam.x), (float) (y - cam.y), (float) (c.at().z + c.v().z * drag - cam.z), k, k, k,
                    (col >> 16 & 255) / 255F, (col >> 8 & 255) / 255F, (col & 255) / 255F, 0);
        }
        links(b, cam);
        doors(b, cam, now);
        draw(b.build(), view, proj, thing);
        RenderSystem.enableCull();
    }

    /** One leaf of a door, from the seam outward. x runs across it, y up, z through it. */
    private static final float[][] LEAF = {
        // from x, y, z to x, y, z, shade, blue, lit
        {0.00F, 0.00F, -0.07F, 1.10F, 0.42F, 0.07F, 0.40F, 1.06F, 0}, {0.00F, 0.42F, -0.06F, 1.10F, 1.12F, 0.06F, 0.62F, 1.05F, 0}, {0.00F, 1.12F, -0.06F, 0.17F, 2.20F, 0.06F, 0.70F, 1.05F, 0},
        {0.93F, 1.12F, -0.06F, 1.10F, 2.20F, 0.06F, 0.60F, 1.05F, 0}, {0.00F, 2.20F, -0.06F, 1.10F, 2.62F, 0.06F, 0.66F, 1.05F, 0}, {0.17F, 1.12F, -0.03F, 0.93F, 2.20F, 0.03F, 0.10F, 1.35F, 0},
        {0.20F, 1.95F, -0.036F, 0.90F, 2.17F, 0.036F, 0.24F, 1.35F, 0}, {0.13F, 1.08F, -0.075F, 0.97F, 1.15F, 0.075F, 0.88F, 1.02F, 0}, {0.13F, 2.17F, -0.075F, 0.97F, 2.24F, 0.075F, 0.88F, 1.02F, 0},
        {0.00F, 0.00F, -0.085F, 0.05F, 2.62F, 0.085F, 0.12F, 1.0F, 0}, {0.22F, 0.72F, -0.10F, 0.29F, 1.02F, 0.10F, 0.90F, 1.0F, 0}, {0.00F, 0.80F, -0.068F, 1.10F, 0.95F, 0.068F, -1, 0, 1}, {0.00F, 2.34F, -0.068F, 1.10F, 2.40F, 0.068F, -1, 0, 1}};

    private static void part(BufferBuilder b, Matrix3f m, Vector3f at, float side, float slide, float up, float k, float[] q, float cr, float cg, float cb, float lit) {
        Vector3f c = new Vector3f(side * (slide + (q[0] + q[3]) / 2) * k, (up + (q[1] + q[4]) / 2) * k, (q[2] + q[5]) / 2 * k).mul(m).add(at);
        box(b, m, c.x, c.y, c.z, (q[3] - q[0]) / 2 * k, (q[4] - q[1]) / 2 * k, (q[5] - q[2]) / 2 * k, cr, cg, cb, lit);
    }

    /** Train doors out of nowhere: they run together, stand, and slide away again. */
    private static void doors(BufferBuilder b, Vec3 cam, float now) {
        for (Fx.Door d : Fx.DOORS) {
            float t = now - d.start(), out = Mth.clamp((t - d.life()) / 7, 0, 1);
            if (t < 0 || out >= 1) continue;
            float in = Mth.clamp(t / (d.mode() == 0 ? 5F : 3.5F), 0, 1), gap = d.mode() == 0 ? 3.4F * (1 - in * in * in) : 1.6F * (1 - in) * (1 - in);
            if (d.mode() == 0 && t > 5 && t < 9) gap = 0.10F * Mth.sin((t - 5) / 4 * Mth.PI);          // it springs back a hair
            gap += out * out * 2.6F;
            float rise = d.mode() == 0 ? 0 : -2.7F * (1 - in) * (1 - in), shrink = Math.min(1, t / 2) * (1 - 0.0F * out);
            int c = com.messickmedia.cursed.Gamble.LAMP[d.color()];
            if (d.color() == com.messickmedia.cursed.Gamble.RAINBOW) c = Mth.hsvToRgb(now * 0.03F % 1, 0.7F, 1);
            float cr = (c >> 16 & 255) / 255F, cg = (c >> 8 & 255) / 255F, cb = (c & 255) / 255F;
            Vector3f at = d.at().subtract(cam).toVector3f();
            int pairs = d.mode() == 0 ? 2 : 1;                                                     // shutting on somebody: one pair in front of him, one behind
            for (int j = 0; j < pairs; j++) {
                Matrix3f m = new Matrix3f().rotateY((float) Math.toRadians(180 - d.yaw()));
                Vector3f p = new Vector3f(at);
                if (d.mode() == 0) p.add(new Vector3f(0, 0, (j == 0 ? 1 : -1) * 0.34F * d.size()).mul(m));
                for (int side = -1; side <= 1; side += 2) {
                    for (float[] q : LEAF) {
                        boolean lit = q[8] > 0;
                        part(b, m, p, side, gap + (d.mode() == 0 ? 0 : 0.0F), rise, d.size() * shrink * (1 - out * 0.15F), q, lit ? cr : q[6], lit ? cg : q[6] * (q[7] + 1) / 2, lit ? cb : q[6] * q[7], lit ? 1 : 0);
                    }
                }
            }
            if (d.mode() == 1) {                                                               // the frame they hang in
                Matrix3f m = new Matrix3f().rotateY((float) Math.toRadians(180 - d.yaw()));
                float k = d.size() * shrink, h = 1 - out;
                float[][] f = {{1.10F, 0, -0.16F, 1.30F, 2.74F, 0.16F}, {-0.1F, 2.62F, -0.18F, 1.30F, 2.62F + 0.36F * h + 0.01F, 0.18F}};
                for (int side = -1; side <= 1; side += 2) for (float[] q : f) part(b, m, at, side, 0, rise, k, q, 0.17F, 0.18F, 0.21F, 0);
                part(b, m, at, 1, 0, rise, k, new float[]{-0.62F, 2.72F, -0.20F, 0.62F, 2.88F, 0.20F}, cr, cg, cb, 1);
            }
        }
    }

    /** The chain between his hand and what flies at the end of it: link by link, sagging a little. */
    private static void links(BufferBuilder b, Vec3 cam) {
        var level = Minecraft.getInstance().level;
        float pt = Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false);
        for (var e : Fx.CHAINS.entrySet()) {
            if (!e.getValue().links() || !(level.getEntity(e.getKey()) instanceof net.minecraft.world.entity.player.Player p) || level.getEntity(e.getValue().entity()) == null) continue;
            Vec3 end = level.getEntity(e.getValue().entity()).getPosition(pt), f = Vec3.directionFromRotation(0, p.getViewYRot(pt)), hand = p.getPosition(pt).add(f.scale(0.55)).add(-f.z * 0.3, 1.28, f.x * 0.3), d = end.subtract(hand);
            double len = d.length();
            if (len < 0.4) continue;
            Vector3f x = d.normalize().toVector3f(), y = new Vector3f(x).cross(0, 1, 0);
            if (y.lengthSquared() < 0.01F) y.set(1, 0, 0);
            y.normalize();
            Vector3f z = new Vector3f(x).cross(y);
            Matrix3f flat = new Matrix3f(x, y, z), up = new Matrix3f(x, z, new Vector3f(y).negate());
            int n = Math.min(120, (int) (len / 0.26));
            for (int i = 0; i < n; i++) {
                double k = (i + 0.5) / n, sag = Math.sin(k * Math.PI) * Math.min(0.5, len * 0.03) + Math.sin(k * 22 + Fx.now() * 1.3) * 0.05 * Math.sin(k * Math.PI);
                Vec3 q = hand.add(d.scale(k)).subtract(cam);
                float c = i % 2 == 0 ? 0.74F : 0.44F;
                box(b, i % 2 == 0 ? flat : up, (float) q.x, (float) (q.y - sag), (float) q.z, 0.165F, 0.085F, 0.032F, c, c * 1.03F, c * 1.1F, 0);
            }
        }
    }

    private static final float[][] FACE = {{1, 0, 0, 0, 1, 0, 0, 0, 1}, {-1, 0, 0, 0, 0, 1, 0, 1, 0}, {0, 1, 0, 0, 0, 1, 1, 0, 0}, {0, -1, 0, 1, 0, 0, 0, 0, 1}, {0, 0, 1, 1, 0, 0, 0, 1, 0}, {0, 0, -1, 0, 1, 0, 1, 0, 0}};

    static void box(BufferBuilder b, Matrix3f r, float x, float y, float z, float hx, float hy, float hz, float cr, float cg, float cb, float ca) {
        Vector3f p = new Vector3f(), n = new Vector3f();
        for (float[] f : FACE) {
            n.set(f[0], f[1], f[2]).mul(r);
            for (int c = 0; c < 4; c++) {
                float u = c == 1 || c == 2 ? 1 : -1, w = c >= 2 ? 1 : -1;
                p.set((f[0] + f[3] * u + f[6] * w) * hx, (f[1] + f[4] * u + f[7] * w) * hy, (f[2] + f[5] * u + f[8] * w) * hz).mul(r);
                b.addVertex(x + p.x, y + p.y, z + p.z).setColor(cr, cg, cb, ca).setNormal(n.x, n.y, n.z);
            }
        }
    }

    private static void quad(BufferBuilder b, Vector3f c, Vector3f right, Vector3f up, float hx, float hy, float r, float g, float kind, int color) { quad(b, c, right, up, hx, hy, r, g, kind, color, 1); }

    private static void quad(BufferBuilder b, Vector3f c, Vector3f right, Vector3f up, float hx, float hy, float r, float g, float kind, int color, float alpha) {
        float cr = (color >> 16 & 255) / 255F, cg = (color >> 8 & 255) / 255F, cb = (color & 255) / 255F;
        for (int i = 0; i < 4; i++) {
            float u = i == 1 || i == 2 ? 1 : -1, v = i >= 2 ? 1 : -1;
            b.addVertex(c.x + right.x * u * hx + up.x * v * hy, c.y + right.y * u * hx + up.y * v * hy, c.z + right.z * u * hx + up.z * v * hy)
                    .setUv(u * 0.5F + 0.5F, v * 0.5F + 0.5F).setColor(Mth.clamp(r, 0, 1), Mth.clamp(g, 0, 1), kind, alpha).setNormal(cr, cg, cb);
        }
    }

    private static Vector3f turn(Vector3f right, Vector3f up, float a) { return new Vector3f(right).mul(Mth.cos(a)).add(new Vector3f(up).mul(Mth.sin(a))); }

    private static void blades(Matrix4f view, Matrix4f proj, Camera camera, Vec3 cam, float now) {
        if (Fx.SLASHES.isEmpty() && Fx.RINGS.isEmpty() && Fx.SPARKS.isEmpty() && Fx.FLASHES.isEmpty() && Fx.CUTS.isEmpty() && Fx.WEBS.isEmpty() && Fx.BOLTS.isEmpty() && Fx.BLASTS.isEmpty()) return;
        Vector3f right = new Vector3f(camera.getLeftVector()).negate(), up = new Vector3f(camera.getUpVector()), to = new Vector3f(camera.getLookVector()).negate();
        RenderSystem.enableBlend();
        RenderSystem.blendFuncSeparate(1, 771, 1, 771);
        RenderSystem.enableDepthTest();
        RenderSystem.depthMask(false);
        RenderSystem.disableCull();
        BufferBuilder b = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR_NORMAL);
        for (Fx.Slash s : Fx.SLASHES) {
            float q = now - s.start(), k = q / s.life();
            if (q < 0 || k > 1) continue;
            Vector3f f = Vec3.directionFromRotation(0, s.yaw()).toVector3f(), r0 = new Vector3f(-f.z, 0, f.x);
            Vector3f x = r0.mul(Mth.cos(s.angle())).add(0, Mth.sin(s.angle()), 0);
            if (s.angle() > 1.4F && s.angle() < 1.8F) x = new Vector3f(0, -1, 0);
            Vector3f c = s.at().subtract(cam).toVector3f().add(new Vector3f(f).mul(s.len() * 0.12F * k));
            quad(b, c, x, f, s.len(), s.len() * 0.8F, Math.min(1, 0.35F + q / 1.6F), 1 - k * k, 0, s.color(), 1 - 0.75F * k);
        }
        for (Fx.Cut s : Fx.CUTS) {
            float q = now - s.start();
            if (q < 0) continue;
            float k = q / s.life();
            Vector3f c = s.at().add(s.v().scale(Math.min(q, s.life()))).subtract(cam).toVector3f(), x = s.axis().toVector3f(), y = new Vector3f(x).cross(new Vector3f(c).normalize());
            if (y.lengthSquared() < 0.01F) continue;
            y.normalize();
            // there in a tick, swells, then closes to a hairline
            float open = q < 1.2F ? 0.55F + 0.75F * q / 1.2F : k < 1 ? 1.3F * (float) Math.pow(1 - k, 1.5) + 0.10F : 0.10F, life = k < 1 ? 1 : 1 - (q - s.life()) / 6F;
            boolean flies = s.v().lengthSqr() > 0;
            if (flies) {
                open = 1;
                life = Math.min(1, 1.6F - 1.6F * k);
                if (life > 0) quad(b, c, x, s.v().normalize().toVector3f(), s.len() * 0.62F, s.len() * 0.42F, 1, life * 0.9F, 0, 0xFFC4C8, 0.55F);
            }
            if (life > 0) quad(b, c, x, y, s.len() / 2, s.width() * 1.9F * open, flies ? 1 : q / 1.2F, life, 0.35F, s.color());
        }
        for (Fx.Web s : Fx.WEBS) {
            float q = now - s.start(), k = q / s.life();
            if (q < 0 || k > 1) continue;
            quad(b, s.at().subtract(cam).toVector3f(), new Vector3f(1, 0, 0), new Vector3f(0, 0, 1), s.size(), s.size(), 1 - (float) Math.pow(1 - Math.min(1, q / 6), 2), 1 - Mth.clamp((k - 0.45F) / 0.55F, 0, 1), 0.6F, s.color());
        }
        for (Fx.Ring s : Fx.RINGS) {
            float k = (now - s.start()) / s.life();
            if (k < 0 || k > 1) continue;
            float z = s.size() * (1 - (1 - k) * (1 - k) * (1 - k));
            quad(b, s.at().subtract(cam).toVector3f(), new Vector3f(1, 0, 0), new Vector3f(0, 0, 1), z, z, 1, 1 - k, 1, s.color());
        }
        java.util.Random r = new java.util.Random();
        for (Fx.Spark s : Fx.SPARKS) {
            float q = now - s.start(), k = q / 8;
            if (q < 0 || k > 1) continue;
            Vector3f c = s.at().subtract(cam).toVector3f().add(new Vector3f(to).mul(0.25F));
            r.setSeed(s.seed());
            float z = s.size(), out = 1 - (1 - k) * (1 - k);
            int n = s.style() == 1 ? 7 : 5;
            for (int i = 0; i < n; i++) {
                float a = (i + r.nextFloat() * 0.8F) / n * Mth.TWO_PI, l = z * (0.35F + 0.75F * r.nextFloat()) * (1 - k * 0.7F), at = z * (0.18F + (0.5F + 0.6F * r.nextFloat()) * out);
                Vector3f d = turn(right, up, a);
                quad(b, new Vector3f(c).add(new Vector3f(d).mul(at + l / 2)), d, turn(right, up, a + Mth.HALF_PI), l / 2, z * 0.026F * (1 - k), 1, 1 - k * k, 0.25F, i % 3 == 0 ? 0xFFFFFF : s.color());
            }
            float g = Mth.clamp(1 - q / 4, 0, 1);
            if (g > 0) quad(b, c, right, up, z * 1.3F * Mth.sin(g * 3.1F) + 0.01F, z * 1.3F * Mth.sin(g * 3.1F) + 0.01F, 1, g, 0.5F, s.color());
        }
        for (Fx.Flash s : Fx.FLASHES) flash(b, s, cam, now, right, up, to, r);
        draw(b.build(), view, proj, blade);
        fire(view, proj, cam, now, right, up, to, r);
        RenderSystem.disableBlend();
        RenderSystem.enableCull();
    }

    /** Black Flash: black lightning with a red rim, torn out of the point of impact and redrawn every other tick. */
    private static void flash(BufferBuilder b, Fx.Flash s, Vec3 cam, float now, Vector3f right, Vector3f up, Vector3f to, java.util.Random r) {
        float q = now - s.start(), k = q / 16;
        if (q < 0 || k > 1) return;
        Vector3f c = s.at().subtract(cam).toVector3f().add(new Vector3f(to).mul(0.4F));
        int red = 0xFF1A2A;
        r.setSeed(s.seed() + (int) (q / 2) * 31L);
        float grow = 1 - (float) Math.pow(1 - Math.min(1, q / 4), 3), life = 1 - Mth.clamp((k - 0.45F) / 0.55F, 0, 1);
        int n = k < 0.5F ? 11 : 7;
        for (int i = 0; i < n; i++) {
            float a = (i + r.nextFloat() * 0.9F) / n * Mth.TWO_PI, len = (1.3F + 3.0F * r.nextFloat()) * grow, w = (0.20F + 0.14F * r.nextFloat()) * life;
            Vector3f from = new Vector3f(c).add(turn(right, up, a).mul(0.12F));
            int parts = 6;
            for (int j = 0; j < parts; j++) {
                float bend = a + (r.nextFloat() - 0.5F) * 1.75F, l = len / parts * (0.8F + 0.5F * r.nextFloat()), t = 1 - j / (float) parts;
                Vector3f d = turn(right, up, bend), next = new Vector3f(from).add(new Vector3f(d).mul(l));
                quad(b, new Vector3f(from).lerp(next, 0.5F), d, turn(right, up, bend + Mth.HALF_PI), l / 2 + w * t * 0.35F, w * t + 0.012F, 1, life, 0.75F, red);
                if (j == 2 && r.nextBoolean()) {
                    float f = bend + (r.nextBoolean() ? 0.9F : -0.9F);
                    Vector3f e = turn(right, up, f);
                    quad(b, new Vector3f(next).add(new Vector3f(e).mul(l * 0.6F)), e, turn(right, up, f + Mth.HALF_PI), l * 0.62F, w * 0.42F, 1, life, 0.75F, red);
                }
                from = next;
            }
        }
        float g = Mth.clamp(1 - q / 7, 0, 1);
        if (g > 0) quad(b, c, right, up, 2.6F * g, 2.6F * g, 1, g, 0.5F, red);
    }

    /** The flame a charged blow leaves at the place it landed. */
    private static void fire(Matrix4f view, Matrix4f proj, Vec3 cam, float now, Vector3f right, Vector3f up, Vector3f to, java.util.Random r) {
        if (Flames.shader == null) return;
        if (Fx.BOLTS.isEmpty() && Fx.BLASTS.isEmpty() && Fx.SPARKS.stream().allMatch(s -> s.color() == 0xFFFFFF || now < s.start() || now > s.start() + 9)) return;
        BufferBuilder b = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
        for (Fx.Spark s : Fx.SPARKS) {
            float q = now - s.start(), k = q / 9;
            if (q < 0 || k > 1 || s.color() == 0xFFFFFF) continue;
            float z = s.size() * (s.style() == 0 ? 0.80F : 1.05F) * (Minecraft.getInstance().options.getCameraType().isFirstPerson() ? 0.75F : 1);
            Vector3f p = s.at().subtract(cam).toVector3f().add(new Vector3f(to).mul(-0.1F));
            Flames.tongue(b, p, up, right, z, z * 2, 0.5F, s.color(), s.seed(), 100, 1 - k);
        }
        for (Fx.Blast s : Fx.BLASTS) {                                                  // one great pillar with its two shoulders
            float q = now - s.start(), k = q / s.life();
            if (q < 0 || k > 1) continue;
            float grow = 1 - (float) Math.pow(1 - Math.min(1, q / 5), 3), z = s.size() * grow * (1 + 0.12F * k), life = 1 - k * k;
            Vector3f p = s.at().subtract(cam).toVector3f(), side = new Vector3f(right.x, 0, right.z).normalize(), y = new Vector3f(0, 1, 0);
            for (int i = -1; i <= 1; i += 2) Flames.tongue(b, new Vector3f(p).add(new Vector3f(side).mul(i * z * 0.62F)), y, side, z * 0.55F, z * 1.35F, 0.05F, s.color(), s.seed() + 5 + i, 0, life);
            Flames.tongue(b, p, y, side, z * 0.92F, z * 2.5F, 0.04F, s.color(), s.seed(), 0, life);
            Flames.tongue(b, new Vector3f(p).add(new Vector3f(to).mul(0.4F)), y, side, z * 0.42F, z * 1.6F, 0.04F, 0xFFD070, s.seed() + 20, 0, life);
        }
        for (Fx.Bolt s : Fx.BOLTS) {
            float q = now - s.start();
            if (q < 0) continue;
            Vector3f p = s.at().add(s.v().scale(q)).subtract(cam).toVector3f(), back = s.v().normalize().scale(-1).toVector3f(), side = new Vector3f(back).cross(new Vector3f(p).normalize());
            if (side.lengthSquared() < 0.0004F) side.set(right);
            side.normalize();
            float len = Math.min(7, 1.5F + (float) s.v().length() * q);
            Flames.tongue(b, p, back, side, 0.75F, len, 0.06F, Shrine.FIRE, 7, 0, 1);
            Flames.tongue(b, p, back, side, 0.34F, len * 0.62F, 0.03F, 0xFFE08A, 21, 0, 1);
        }
        draw(b.build(), view, proj, Flames.shader);
    }

    /** The spheres, drawn over everything else with the finished picture bent behind them. */
    private static void orbs(RenderTarget main, Matrix4f view, Matrix4f proj, Camera camera, Vec3 cam, float now) {
        boolean shell = outside();
        if (orb == null || Fx.ORBS.isEmpty() && Fx.LENSES.isEmpty() && Flames.HELD.isEmpty() && !shell) return;
        boolean bend = !Settings.low() && !Settings.pack();
        if (bend) {
            size(main);
            copyColor(main, copy);
            if (deep == null) deep = target(w, h, true);
            deep.copyDepthFrom(main);                                                    // where things are, so the light can end softly on them
            main.bindWrite(true);
            RenderSystem.setShaderTexture(0, copy.getColorTextureId());
            RenderSystem.setShaderTexture(1, deep.getDepthTextureId());
        }
        orb.safeGetUniform("Size").set(bend ? main.width : 0F, bend ? main.height : 0F);
        orb.safeGetUniform("Deep").set(bend ? proj.m22() : 0F, bend ? proj.m32() : 0F);
        orb.safeGetUniform("Time").set(now / 20F % 3600);
        Vector3f right = new Vector3f(camera.getLeftVector()).negate(), up = new Vector3f(camera.getUpVector());
        float pt = Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false);
        BufferBuilder b = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
        if (shell) {
            float t = Fx.domainTime(), z = 17 * ss(Fx.burst(), Fx.burst() + 9, t) * (1 - ss(Fx.fade() + 6, Fx.end() - 2, t));
            Vector3f c = Fx.centre.subtract(cam).toVector3f();
            float d = c.length();
            if (z > 0.1F && d > z + 0.3F) {                                                  // the picture of a sphere, held up at its nearest point
                float near = d - z, look = near * (float) Math.tan(Math.asin(z / d));
                ball(b, new Vector3f(c).mul(near / d), right, up, look, 3, 1, 5, 0);
            }
        }
        for (Fx.Lens s : Fx.LENSES) {
            float q = now - s.start(), k = q / s.life();
            if (q < 0 || k > 1) continue;
            Vector3f c = s.at().subtract(cam).toVector3f(), x = right, y = up;
            if (s.face() != null) {
                Vector3f f = s.face().toVector3f().normalize(), eye = new Vector3f(c).normalize();   // half toward the one who looks, or it is a line
                f.mul(f.dot(eye) > 0 ? 1 : -1).add(eye.mul(1.1F)).normalize();
                x = new Vector3f(f).cross(0, 1, 0);
                if (x.lengthSquared() < 0.01F) x.set(1, 0, 0);
                x.normalize();
                y = new Vector3f(x).cross(f).normalize();
            }
            ball(b, c, x, y, s.size() * (s.kind() == 4 ? 0.55F + 0.45F * k : 1), s.kind(), 1, s.seed(), k);
        }
        for (Fx.Orb o : Fx.ORBS.values()) {
            Vec3 at = o.atO.lerp(o.at, pt);
            boolean ball = o.kind >= 6;
            int kind = ball ? 6 : o.kind, tone = ball ? o.kind / 8 : 3;
            float z = Mth.lerp(pt, o.sizeO, o.size), life = 1;
            if (o.over >= 0) {
                float k = Mth.clamp((now - o.over) / 6, 0, 1);
                z *= ball ? 1 - k : o.kind == 0 ? (1 - k) * (1 - k) : o.kind == 1 ? 1 + k * 5 : 1 + 0.4F * k;
                life = 1 - k;
            }
            if (o.over < 0 && ball && o.v.lengthSqr() > 0.05) for (int i = 5; i > 0; i--) ball(b, at.subtract(o.v.scale(i * 0.16)).subtract(cam).toVector3f(), right, up, z * (1 - i * 0.05F), kind, 0.30F - i * 0.05F, tone, 0);
            else if (o.over < 0 && o.v.lengthSqr() > 0.6) for (int i = 4; i > 0; i--)               // it drags its own light along
                ball(b, at.subtract(o.v.scale(i * 0.42)).subtract(cam).toVector3f(), right, up, z * (1 - i * 0.17F), o.kind, 0.34F - i * 0.06F, i * 7, 0);
            ball(b, at.subtract(cam).toVector3f(), right, up, z, kind, ball ? 1 : life, tone, 0);
        }
        for (Flames.Held s : Flames.HELD) ball(b, s.at(), right, up, s.size(), s.kind(), 1, 3, 0);
        RenderSystem.enableBlend();
        RenderSystem.blendFuncSeparate(1, 771, 1, 771);
        RenderSystem.enableDepthTest();
        RenderSystem.depthFunc(bend && !shell ? 519 : 515);
        RenderSystem.depthMask(false);
        RenderSystem.disableCull();
        draw(b.build(), view, proj, orb);
        RenderSystem.depthFunc(515);
        RenderSystem.disableBlend();
        RenderSystem.enableCull();
    }

    /** r is the radius of the sphere itself; the card is four times as wide, for what it does to the air. */
    private static void ball(BufferBuilder b, Vector3f c, Vector3f right, Vector3f up, float r, int kind, float life, int seed, float along) {
        float z = r * 4, d = c.length();
        if (kind < 3 || kind == 6) along = r / 8;                                                      // how thick it is
        if (kind < 3 && d > 2.5F) {                                                      // drawn nearer and smaller, so the floor does not cut it off
            float k = (d - Math.min(r * 0.7F, d * 0.5F)) / d;
            c = new Vector3f(c).mul(k);
            z *= k;
        }
        for (int i = 0; i < 4; i++) {
            float u = i == 1 || i == 2 ? 1 : -1, v = i >= 2 ? 1 : -1;
            b.addVertex(c.x + (right.x * u + up.x * v) * z, c.y + (right.y * u + up.y * v) * z, c.z + (right.z * u + up.z * v) * z)
                    .setUv(u * 0.5F + 0.5F, v * 0.5F + 0.5F).setColor(kind / 8F, Mth.clamp(life, 0, 1), seed / 60F, Mth.clamp(along, 0, 1));
        }
    }

    private static void blurInto(RenderTarget src, TextureTarget one, TextureTarget two, int rounds) {
        for (int i = 0; i < rounds; i++) {
            two.bindWrite(true);
            RenderSystem.setShaderTexture(0, (i == 0 ? src : one).getColorTextureId());
            blur.safeGetUniform("Step").set((1F + i) / two.width, 0F);
            full(blur);
            one.bindWrite(true);
            RenderSystem.setShaderTexture(0, two.getColorTextureId());
            blur.safeGetUniform("Step").set(0F, (1F + i) / two.height);
            full(blur);
        }
    }

    private static void post(RenderTarget main, float now, boolean frame, float t, boolean cut, boolean realm) {
        size(main);
        RenderSystem.disableDepthTest();
        RenderSystem.depthMask(false);
        RenderSystem.disableBlend();
        copyColor(main, copy);
        boolean glow = Settings.high() || realm, inside = realm && t >= Fx.burst() + 6 && t < Fx.fade() + 10, full = inside && radius(t) > 150;
        float flash = 0;
        if (realm && t >= Fx.burst() && t < Fx.burst() + 5) flash = (Fx.closed() ? 0.8F : 0.35F) * (1 - (t - Fx.burst()) / 5);
        if (realm && !Fx.closed() && t >= Shrine.LAST + 3 && t < Shrine.LAST + 9) flash = 0.22F * (1 - (t - Shrine.LAST - 3) / 6);
        if (glow) {
            a2.bindWrite(true);
            RenderSystem.setShaderTexture(0, copy.getColorTextureId());
            bright.safeGetUniform("Cut").set(cut ? 0.35F : full ? Fx.beach || Fx.flowers ? 0.985F : Fx.swords ? 0.95F : Fx.closed() ? 0.72F : 0.60F : 0.93F);
            full(bright);
            blurInto(a2, a1, a2, 2);
            blurInto(a1, b1, b2, 1);
        }
        main.bindWrite(true);
        RenderSystem.setShaderTexture(0, copy.getColorTextureId());
        RenderSystem.setShaderTexture(1, a1.getColorTextureId());
        RenderSystem.setShaderTexture(2, b1.getColorTextureId());
        grade.safeGetUniform("Glow").set(cut ? 0.7F : full ? 0.50F : glow ? 0.34F * (Fx.ORBS.isEmpty() && Flames.HELD.isEmpty() ? Mth.clamp(Fx.kick * 6, 0, 1) : 1) : 0F);
        grade.safeGetUniform("Flash").set(flash);
        grade.safeGetUniform("Impact").set(Mth.clamp(Fx.kick, 0, 1));
        grade.safeGetUniform("Frame").set(frame ? (float) Fx.frame : 0F);
        grade.safeGetUniform("Vig").set(inside ? 0.5F : 0F);
        grade.safeGetUniform("Time").set(now / 20F);
        full(grade);
    }
}
