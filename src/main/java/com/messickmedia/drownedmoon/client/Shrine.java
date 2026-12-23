package com.messickmedia.drownedmoon.client;

import java.io.DataInputStream;
import java.util.ArrayList;
import java.util.List;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexBuffer;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.ShaderInstance;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import com.messickmedia.drownedmoon.DrownedMoon;
import com.messickmedia.drownedmoon.Power;

/** The shrine: about 7,600 boxes baked into one GPU buffer per part, each part rising on its own clock. */
final class Shrine {
    private Shrine() {}

    private record Part(float delay, float x, float z, float tilt, VertexBuffer mesh) {}

    static final float AWAY = 42;
    private static final float DEPTH = 40, TIME = 15;
    private static List<Part> parts;

    static List<Float> landings() {
        List<Float> out = new ArrayList<>();
        if (parts != null) for (Part p : parts) if (p.delay < 0.31F) out.add(land(p));
        return out;
    }

    private static float land(Part p) {
        return Power.RISE + p.delay * 44 + TIME * 0.74F;
    }

    /** Comes up fast, overshoots, drops and settles: heavy, not floaty. */
    static float height(float delay, float t) {
        float k = (t - Power.RISE - delay * 44) / TIME;
        if (k <= 0) return -DEPTH;
        if (k < 0.5F) {
            float u = 1 - k / 0.5F;
            return -DEPTH * u * u * u + 1.5F * (1 - u * u);
        }
        if (k < 0.74F) {
            float u = (k - 0.5F) / 0.24F;
            return 1.5F * (1 - u * u);
        }
        float u = k - 0.74F;
        return (float) (Math.exp(-u * 9) * Math.sin(u * 34) * -0.32);
    }

    static void load() {
        if (parts != null) return;
        parts = new ArrayList<>();
        try (var in = new DataInputStream(new java.io.BufferedInputStream(Minecraft.getInstance().getResourceManager().open(DrownedMoon.id("shrine.bin"))))) {
            int nm = in.readInt();
            float[][] mats = new float[nm][4];
            for (float[] m : mats) for (int i = 0; i < 4; i++) m[i] = in.readFloat();
            int ng = in.readInt();
            for (int g = 0; g < ng; g++) {
                float delay = in.readFloat(), x = in.readFloat(), z = in.readFloat(), tilt = in.readFloat();
                int n = in.readInt();
                try (ByteBufferBuilder bytes = new ByteBufferBuilder(n * 24 * 20)) {
                    BufferBuilder b = new BufferBuilder(bytes, VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR_NORMAL);
                    float[] v = new float[9];
                    for (int i = 0; i < n; i++) {
                        for (int k = 0; k < 9; k++) v[k] = in.readFloat();
                        float[] m = mats[in.readByte()];
                        Matrix3f r = new Matrix3f().rotateZ((float) Math.toRadians(v[8])).rotateY((float) Math.toRadians(v[7])).rotateX((float) Math.toRadians(v[6]));
                        box(b, r, v[0], v[1], v[2], v[3] / 2, v[4] / 2, v[5] / 2, m[0], m[1], m[2], m[3]);
                    }
                    VertexBuffer vb = new VertexBuffer(VertexBuffer.Usage.STATIC);
                    vb.bind();
                    vb.upload(b.buildOrThrow());
                    VertexBuffer.unbind();
                    parts.add(new Part(delay, x, z, tilt, vb));
                }
            }
        } catch (java.io.IOException e) {
            throw new java.io.UncheckedIOException(e);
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

    static void draw(Matrix4f view, Matrix4f proj, ShaderInstance shader, org.joml.Vector3f origin, float yaw, float t, boolean mirror, float dim) {
        shader.safeGetUniform("Mode").set(mirror ? 1F : 0F);
        shader.safeGetUniform("Dim").set(dim);
        RenderSystem.disableCull();
        for (Part p : parts) {
            float y = height(p.delay, t);
            if (t > Power.FADE) y -= (t - Power.FADE) * (t - Power.FADE) * 0.09F;
            if (y <= -DEPTH) continue;
            Matrix4f m = new Matrix4f(view).translate(origin);
            if (mirror) m.scale(1, -1, 1);
            m.rotateY((float) Math.toRadians(180 - yaw)).translate(p.x, y, p.z).rotateZ((float) Math.toRadians(p.tilt));
            shader.safeGetUniform("Origin").set(p.x, y, p.z);
            p.mesh.bind();
            p.mesh.drawWithShader(m, proj, shader);
        }
        VertexBuffer.unbind();
        RenderSystem.enableCull();
    }
}
