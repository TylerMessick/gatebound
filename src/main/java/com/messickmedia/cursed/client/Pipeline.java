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

/** Draws what hits leave in the air, then treats the picture. Nothing runs while nothing is happening. */
final class Pipeline {
    private Pipeline() {}

    static ShaderInstance thing, blade, bright, blur, grade;
    private static TextureTarget copy, a1, a2, b1, b2;
    private static int w, h;

    private static void size(RenderTarget main) {
        if (copy != null && w == main.width && h == main.height) return;
        if (copy != null) for (TextureTarget t : new TextureTarget[]{copy, a1, a2, b1, b2}) t.destroyBuffers();
        w = main.width;
        h = main.height;
        copy = target(w, h, false);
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

    static void render(Matrix4f view, Matrix4f proj, Camera camera) {
        if (!Fx.active() || blade == null || grade == null) return;
        RenderTarget main = Minecraft.getInstance().getMainRenderTarget();
        float now = Fx.now();
        Vec3 cam = camera.getPosition();
        Matrix4fStack stack = RenderSystem.getModelViewStack();
        stack.pushMatrix();
        stack.identity();
        RenderSystem.applyModelViewMatrix();
        main.bindWrite(true);
        cubes(view, proj, cam, now);
        blades(view, proj, camera, cam, now);
        boolean frame = now < Fx.frameUntil;
        if (!Settings.low() && !Settings.pack() && (frame || Fx.kick > 0.06F || Settings.high())) post(main, now, frame);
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
    private static void cubes(Matrix4f view, Matrix4f proj, Vec3 cam, float now) {
        if (Fx.CUBES.isEmpty()) return;
        RenderSystem.enableDepthTest();
        RenderSystem.depthMask(true);
        RenderSystem.disableCull();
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
        draw(b.build(), view, proj, thing);
        RenderSystem.enableCull();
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
        if (Fx.SLASHES.isEmpty() && Fx.RINGS.isEmpty() && Fx.SPARKS.isEmpty() && Fx.FLASHES.isEmpty()) return;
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
            int n = s.style() == 1 ? 15 : 10;
            for (int i = 0; i < n; i++) {
                float a = (i + r.nextFloat() * 0.8F) / n * Mth.TWO_PI, l = z * (0.35F + 0.75F * r.nextFloat()) * (1 - k * 0.7F), at = z * (0.18F + (0.5F + 0.6F * r.nextFloat()) * out);
                Vector3f d = turn(right, up, a);
                quad(b, new Vector3f(c).add(new Vector3f(d).mul(at + l / 2)), d, turn(right, up, a + Mth.HALF_PI), l / 2, z * 0.050F * (1 - k), 1, 1 - k * k, 0.25F, i % 3 == 0 ? 0xFFFFFF : s.color());
            }
            float g = Mth.clamp(1 - q / 4, 0, 1);
            if (g > 0) quad(b, c, right, up, z * 1.3F * Mth.sin(g * 3.1F) + 0.01F, z * 1.3F * Mth.sin(g * 3.1F) + 0.01F, 1, g, 0.5F, s.color());
            quad(b, c, right, up, z * (0.3F + 1.0F * out), z * (0.3F + 1.0F * out), 1, (1 - k) * 0.28F, 1, s.color());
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
        quad(b, c, right, up, 0.4F + 2.6F * grow, 0.4F + 2.6F * grow, 1, life * 0.45F, 1, red);
    }

    /** The flame a charged blow leaves at the place it landed. */
    private static void fire(Matrix4f view, Matrix4f proj, Vec3 cam, float now, Vector3f right, Vector3f up, Vector3f to, java.util.Random r) {
        if (Flames.shader == null) return;
        BufferBuilder b = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
        for (Fx.Spark s : Fx.SPARKS) {
            float q = now - s.start(), k = q / 9;
            if (q < 0 || k > 1 || s.color() == 0xFFFFFF) continue;
            r.setSeed(s.seed());
            int n = s.style() == 0 ? 3 : 8;
            float z = s.size() * (s.style() == 0 ? 0.20F : 0.27F);
            for (int i = 0; i < n; i++) {
                float a = (i + r.nextFloat()) / n * Mth.TWO_PI, out = z * (0.6F + 3.2F * (1 - (1 - k) * (1 - k))) * (0.6F + 0.6F * r.nextFloat());
                Vector3f d = turn(right, up, a), p = s.at().subtract(cam).toVector3f().add(new Vector3f(to).mul(0.2F)).add(new Vector3f(d).mul(out));
                Vector3f u = new Vector3f(d).mul(s.style() == 0 ? 0.5F : 1.2F).add(new Vector3f(up).mul(0.6F)).normalize();
                Flames.tongue(b, p, u, new Vector3f(to).cross(u).normalize(), z * (1 - k * 0.8F), z * 2.6F * (1 - k * 0.6F), s.color(), s.seed() + i, 1 - k * k);
            }
        }
        draw(b.build(), view, proj, Flames.shader);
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

    private static void post(RenderTarget main, float now, boolean frame) {
        size(main);
        RenderSystem.disableDepthTest();
        RenderSystem.depthMask(false);
        RenderSystem.disableBlend();
        copyColor(main, copy);
        boolean glow = Settings.high();
        if (glow) {
            a2.bindWrite(true);
            RenderSystem.setShaderTexture(0, copy.getColorTextureId());
            bright.safeGetUniform("Cut").set(0.93F);
            full(bright);
            blurInto(a2, a1, a2, 2);
            blurInto(a1, b1, b2, 1);
        }
        main.bindWrite(true);
        RenderSystem.setShaderTexture(0, copy.getColorTextureId());
        RenderSystem.setShaderTexture(1, a1.getColorTextureId());
        RenderSystem.setShaderTexture(2, b1.getColorTextureId());
        grade.safeGetUniform("Glow").set(glow ? 0.34F * Mth.clamp(Fx.kick * 6, 0, 1) : 0F);
        grade.safeGetUniform("Flash").set(0F);
        grade.safeGetUniform("Impact").set(Mth.clamp(Fx.kick, 0, 1));
        grade.safeGetUniform("Frame").set(frame ? Fx.frameRed ? 3F : 2F : 0F);
        grade.safeGetUniform("Vig").set(0F);
        grade.safeGetUniform("Time").set(now / 20F);
        full(grade);
    }
}
