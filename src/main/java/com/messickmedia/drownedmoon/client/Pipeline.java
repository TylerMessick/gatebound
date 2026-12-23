package com.messickmedia.drownedmoon.client;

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

import com.messickmedia.drownedmoon.Power;

/** Draws the world twice over: Minecraft's own frame, then the power on top of it. */
final class Pipeline {
    private Pipeline() {}

    static ShaderInstance domain, thing, blade, bright, blur, grade;
    private static TextureTarget ground, copy, mirror, a1, a2, b1, b2;
    private static int w, h;

    private static void size(RenderTarget main) {
        if (copy != null && w == main.width && h == main.height) return;
        if (copy != null) for (TextureTarget t : new TextureTarget[]{ground, copy, mirror, a1, a2, b1, b2}) t.destroyBuffers();
        w = main.width;
        h = main.height;
        ground = target(w, h, true);
        copy = target(w, h, true);
        mirror = target(w / 2, h / 2, true);
        a1 = target(w / 4, h / 4, false);
        a2 = target(w / 4, h / 4, false);
        b1 = target(w / 12, h / 12, false);
        b2 = target(w / 12, h / 12, false);
    }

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

    private static float ss(float a, float b, float x) {
        x = Mth.clamp((x - a) / (b - a), 0, 1);
        return x * x * (3 - 2 * x);
    }

    static float radius(float t) {
        if (t < Power.BURST) return 0;
        if (t > Power.FADE) return 200 * (1 - ss(Power.FADE + 4, Power.END - 1, t));
        float k = Mth.clamp((t - Power.BURST) / 24F, 0, 1);
        return 0.6F + (float) Math.pow(k, 2.5) * 200;
    }

    /** Remembers where the ground was before anything living is drawn, so the flood can take the one and spare the other. */
    static void ground() {
        if (Fx.domainTime() < 0) return;
        RenderTarget main = Minecraft.getInstance().getMainRenderTarget();
        size(main);
        ground.copyDepthFrom(main);
        main.bindWrite(true);
    }

    static void render(Matrix4f view, Matrix4f proj, Camera camera) {
        if (!Fx.active() || domain == null || grade == null) return;
        Minecraft mc = Minecraft.getInstance();
        RenderTarget main = mc.getMainRenderTarget();
        size(main);
        float now = Fx.now(), t = Fx.domainTime(), time = now / 20F;
        Vec3 cam = camera.getPosition();
        float r = t >= 0 ? radius(t) : 0;
        boolean cut = Fx.cutIn();
        Matrix4fStack stack = RenderSystem.getModelViewStack();
        stack.pushMatrix();
        stack.identity();
        RenderSystem.applyModelViewMatrix();
        RenderSystem.disableBlend();

        if (t >= 0) {
            Shrine.load();
            Vector3f fwd = Vec3.directionFromRotation(0, Fx.yaw).toVector3f();
            Vector3f origin = new Vector3f((float) (Fx.centre.x - cam.x) + fwd.x * Shrine.AWAY, (float) (Fx.centre.y - cam.y), (float) (Fx.centre.z - cam.z) + fwd.z * Shrine.AWAY);
            thing.safeGetUniform("Time").set(time);
            boolean shrine = r > 30 && t > Power.RISE;
            mirror.clear(Minecraft.ON_OSX);
            if (shrine) {
                mirror.bindWrite(true);
                RenderSystem.enableDepthTest();
                RenderSystem.depthFunc(515);
                RenderSystem.depthMask(true);
                Shrine.draw(view, proj, thing, origin, Fx.yaw, t, true, 1);
            }
            copyColor(main, copy);
            copy.copyDepthFrom(main);
            main.bindWrite(true);
            Matrix4f mat = new Matrix4f(proj).mul(view);
            domain.safeGetUniform("Mat").set(mat);
            domain.safeGetUniform("InvMat").set(new Matrix4f(mat).invert());
            domain.safeGetUniform("Cam").set((float) (cam.x - Fx.centre.x), (float) (cam.y - Fx.centre.y), (float) (cam.z - Fx.centre.z));
            domain.safeGetUniform("Fwd").set(fwd.x, fwd.z);
            domain.safeGetUniform("Rad").set(r);
            domain.safeGetUniform("Time").set(time);
            domain.safeGetUniform("Wake").set(Mth.clamp((t - Power.RISE - 10) / 60F, 0, 1));
            float ci = cut ? ss(0, 3, t) : 0, orb = cut ? ss(12, 28, t) * (t > 34 ? 1 - 0.86F * ss(34, 45, t) : 1) : 0;
            var p = mc.player.getPosition(mc.getTimer().getGameTimeDeltaPartialTick(false));
            domain.safeGetUniform("CutIn").set(ci);
            domain.safeGetUniform("Orb").set(orb * (1 + 0.05F * Mth.sin(now * 2.2F)));
            domain.safeGetUniform("Eyes").set(cut ? ss(9, 12, t) * (1 - ss(31, 35, t)) : 0);
            domain.safeGetUniform("Caster").set((float) (p.x - cam.x), (float) (p.y - cam.y), (float) (p.z - cam.z));
            domain.safeGetUniform("Look").set(fwd.x, 0, fwd.z);
            RenderSystem.setShaderTexture(0, copy.getColorTextureId());
            RenderSystem.setShaderTexture(1, copy.getDepthTextureId());
            RenderSystem.setShaderTexture(2, mirror.getColorTextureId());
            RenderSystem.setShaderTexture(3, ground.getDepthTextureId());
            RenderSystem.enableDepthTest();
            RenderSystem.depthFunc(519);
            RenderSystem.depthMask(true);
            full(domain);
            RenderSystem.depthFunc(515);
            if (shrine) Shrine.draw(view, proj, thing, origin, Fx.yaw, t, false, 1);
        }
        main.bindWrite(true);
        if (!cut) {
            cubes(view, proj, cam, now, r);
            blades(view, proj, camera, cam, now);
        }
        post(main, now, t, cut, time);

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
        if (Fx.CUBES.isEmpty()) return;
        RenderSystem.enableDepthTest();
        RenderSystem.depthMask(true);
        RenderSystem.disableCull();
        thing.safeGetUniform("Mode").set(r > 12 ? 3F : 2F);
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
            Shrine.box(b, m, (float) (c.at().x + c.v().x * drag - cam.x), (float) (y - cam.y), (float) (c.at().z + c.v().z * drag - cam.z), k, k, k,
                    (col >> 16 & 255) / 255F, (col >> 8 & 255) / 255F, (col & 255) / 255F, 0);
        }
        draw(b.build(), view, proj, thing);
        RenderSystem.enableCull();
    }

    private static void quad(BufferBuilder b, Vector3f c, Vector3f right, Vector3f up, float hx, float hy, float r, float g, float kind) {
        for (int i = 0; i < 4; i++) {
            float u = i == 1 || i == 2 ? 1 : -1, v = i >= 2 ? 1 : -1;
            b.addVertex(c.x + right.x * u * hx + up.x * v * hy, c.y + right.y * u * hx + up.y * v * hy, c.z + right.z * u * hx + up.z * v * hy)
                    .setUv(u * 0.5F + 0.5F, v * 0.5F + 0.5F).setColor(Mth.clamp(r, 0, 1), Mth.clamp(g, 0, 1), kind, 0);
        }
    }

    private static void blades(Matrix4f view, Matrix4f proj, Camera camera, Vec3 cam, float now) {
        if (Fx.SLASHES.isEmpty() && Fx.RINGS.isEmpty()) return;
        Vector3f right = new Vector3f(camera.getLeftVector()).negate(), up = new Vector3f(camera.getUpVector());
        RenderSystem.enableBlend();
        RenderSystem.blendFuncSeparate(1, 771, 1, 771);
        RenderSystem.enableDepthTest();
        RenderSystem.depthMask(false);
        RenderSystem.disableCull();
        BufferBuilder b = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
        for (Fx.Slash s : Fx.SLASHES) {
            float q = now - s.start();
            if (q < 0) continue;
            float k = q / s.life();
            Vector3f c = s.at().subtract(cam).toVector3f();
            Vector3f x = new Vector3f(right).mul(Mth.cos(s.angle())).add(new Vector3f(up).mul(Mth.sin(s.angle())));
            Vector3f y = new Vector3f(up).mul(Mth.cos(s.angle())).sub(new Vector3f(right).mul(Mth.sin(s.angle())));
            // arrives in a tick, swells on impact, then closes to a hairline that lingers
            float open = q < 1.2F ? 0.55F + 0.75F * q / 1.2F : k < 1 ? 1.3F * (float) Math.pow(1 - k, 1.5) + 0.10F : 0.10F;
            float life = k < 1 ? 1 : 1 - (q - s.life()) / 8F;
            if (life > 0) quad(b, c, x, y, s.len() / 2, s.width() * open, q / 1.2F, life, 0);
            float g = Mth.clamp(1 - q / Math.min(9, s.life()), 0, 1);
            if (g > 0 && s.width() > 0.3F) {
                float off = (float) (Math.sin(s.at().x * 91 + s.start()) * 0.3 * s.len());
                quad(b, new Vector3f(c).add(new Vector3f(x).mul(off)), right, up, s.width() * 2.6F * Mth.sin(g * 3.14F) + 0.01F, s.width() * 2.6F * Mth.sin(g * 3.14F) + 0.01F, 1, g, 0.5F);
            }
        }
        for (Fx.Ring s : Fx.RINGS) {
            float k = (now - s.start()) / s.life();
            if (k < 0 || k > 1) continue;
            float z = s.size() * (1 - (1 - k) * (1 - k) * (1 - k));
            quad(b, s.at().subtract(cam).toVector3f(), new Vector3f(1, 0, 0), new Vector3f(0, 0, 1), z, z, 1, 1 - k, 1);
        }
        draw(b.build(), view, proj, blade);
        RenderSystem.disableBlend();
        RenderSystem.enableCull();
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

    private static void post(RenderTarget main, float now, float t, boolean cut, float time) {
        RenderSystem.disableDepthTest();
        RenderSystem.depthMask(false);
        RenderSystem.disableBlend();
        copyColor(main, copy);
        boolean inside = t >= Power.BURST + 6 && t < Power.FADE + 10;
        a2.bindWrite(true);
        RenderSystem.setShaderTexture(0, copy.getColorTextureId());
        bright.safeGetUniform("Cut").set(cut ? 0.35F : inside && radius(t) > 150 ? 0.62F : 0.96F);
        full(bright);
        blurInto(a2, a1, a2, 2);
        blurInto(a1, b1, b2, 2);
        main.bindWrite(true);
        RenderSystem.setShaderTexture(0, copy.getColorTextureId());
        RenderSystem.setShaderTexture(1, a1.getColorTextureId());
        RenderSystem.setShaderTexture(2, b1.getColorTextureId());
        float flash = 0;
        if (t >= Power.BURST && t < Power.BURST + 5) flash = 0.5F * (1 - (t - Power.BURST) / 5);
        if (t >= Power.LAST + 3 && t < Power.LAST + 9) flash = 0.8F * (1 - (t - Power.LAST - 3) / 6);
        grade.safeGetUniform("Glow").set(cut ? 0.75F : inside && radius(t) > 150 ? 0.62F : 0.30F);
        grade.safeGetUniform("Flash").set(flash);
        grade.safeGetUniform("Impact").set(Mth.clamp(Fx.kick, 0, 1));
        grade.safeGetUniform("Frame").set(now < Fx.frameUntil ? Fx.frameDark ? 1F : 2F : 0F);
        grade.safeGetUniform("Vig").set(inside ? 0.55F : 0.12F);
        grade.safeGetUniform("Time").set(time);
        full(grade);
    }
}
