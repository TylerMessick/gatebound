package com.messickmedia.cursed.client;

import java.util.List;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;
import org.joml.Vector3f;

/** Draws the boxes of a limb in two halves with a mitred joint. Works on skin, sleeves and armor alike, because it works on whatever boxes the part has. */
public final class Bend implements VertexConsumer {
    private static final Bend IN = new Bend();
    private static final PoseStack.Pose STILL = new PoseStack().last();
    private final float[] v = new float[4 * 8];
    private int n;
    private PoseStack.Pose pose;
    private VertexConsumer to;
    private int light, overlay, color;
    private float angle, joint, sin, cos, hs, hc, wide;

    public static void draw(List<ModelPart.Cube> cubes, float angle, float joint, PoseStack.Pose pose, VertexConsumer to, int light, int overlay, int color) {
        Bend b = IN;
        b.n = 0;
        b.pose = pose;
        b.to = to;
        b.light = light;
        b.overlay = overlay;
        b.color = color;
        b.angle = angle;
        b.joint = joint / 16;
        b.sin = Mth.sin(angle);
        b.cos = Mth.cos(angle);
        b.hs = Mth.sin(angle / 2);
        b.hc = Mth.cos(angle / 2);
        b.wide = Math.min(1.35F, 1 / Math.max(0.2F, b.hc));
        for (ModelPart.Cube c : cubes) c.compile(STILL, b, light, overlay, color);
    }

    @Override
    public void addVertex(float x, float y, float z, int c, float u, float w, int o, int l, float nx, float ny, float nz) {
        int i = n++ * 8;
        v[i] = x; v[i + 1] = y; v[i + 2] = z; v[i + 3] = u; v[i + 4] = w; v[i + 5] = nx; v[i + 6] = ny; v[i + 7] = nz;
        if (n < 4) return;
        n = 0;
        float lo = Math.min(Math.min(v[1], v[9]), Math.min(v[17], v[25])), hi = Math.max(Math.max(v[1], v[9]), Math.max(v[17], v[25]));
        if (hi <= joint + 1e-4F) side(false);
        else if (lo >= joint - 1e-4F) side(true);
        else {
            side(false);
            side(true);
        }
    }

    /** One half of the box face held in v, cut at the joint. */
    private void side(boolean low) {
        for (int i = 0; i < 4; i++) {
            int a = i * 8;
            boolean in = low ? v[a + 1] >= joint - 1e-4F : v[a + 1] <= joint + 1e-4F;
            if (in) {
                emit(v[a], v[a + 1], v[a + 2], v[a + 3], v[a + 4], a, low);
                continue;
            }
            // on the wrong side: slide along the edge that crosses the joint
            int p = (i + 3) % 4 * 8, q = (i + 1) % 4 * 8;
            int b = Math.abs(v[p + 1] - v[a + 1]) > Math.abs(v[q + 1] - v[a + 1]) ? p : q;
            float k = (joint - v[a + 1]) / (v[b + 1] - v[a + 1]);
            emit(Mth.lerp(k, v[a], v[b]), joint, Mth.lerp(k, v[a + 2], v[b + 2]), Mth.lerp(k, v[a + 3], v[b + 3]), Mth.lerp(k, v[a + 4], v[b + 4]), a, low);
        }
    }

    private final Vector3f at = new Vector3f(), no = new Vector3f();

    private void emit(float x, float y, float z, float u, float w, int a, boolean low) {
        float ny = v[a + 6], nz = v[a + 7];
        if (Math.abs(y - joint) < 2e-4F) {                                       // the ring both halves share
            float d = z * wide;
            y = joint - d * hs;
            z = d * hc;
        } else if (low) {
            float d = y - joint;
            float yy = joint + d * cos - z * sin;
            z = d * sin + z * cos;
            y = yy;
        }
        if (low) {
            float yy = ny * cos - nz * sin;
            nz = ny * sin + nz * cos;
            ny = yy;
        }
        pose.pose().transformPosition(x, y, z, at);
        pose.transformNormal(v[a + 5], ny, nz, no);
        to.addVertex(at.x, at.y, at.z, color, u, w, overlay, light, no.x, no.y, no.z);
    }

    /** Moves the stack to the lower half, for whatever is held or burns there. */
    static void follow(PoseStack ps, ModelPart p) {
        Rig.Bendy b = Rig.bendy(p);
        if (b.cursed$angle() == 0) return;
        ps.translate(0, b.cursed$joint() / 16, 0);
        ps.mulPose(com.mojang.math.Axis.XP.rotation(b.cursed$angle()));
        ps.translate(0, -b.cursed$joint() / 16, 0);
    }

    @Override public VertexConsumer addVertex(float x, float y, float z) { return this; }
    @Override public VertexConsumer setColor(int r, int g, int b, int a) { return this; }
    @Override public VertexConsumer setUv(float u, float v) { return this; }
    @Override public VertexConsumer setUv1(int u, int v) { return this; }
    @Override public VertexConsumer setUv2(int u, int v) { return this; }
    @Override public VertexConsumer setNormal(float x, float y, float z) { return this; }
}
