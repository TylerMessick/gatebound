package com.messickmedia.cursed.client;

import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;
import org.joml.Matrix3f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** The skeleton: hips, spine, head, and limbs that bend at elbow and knee. Hands and feet are given places, the joints follow. Same maths as tools/rig.py. */
public final class Rig {
    private Rig() {}

    static final int RS = 0, RU = 1, RF = 2, LP = 3, LY = 4, LR = 5, HY = 6, HP = 7, HW = 8, RH = 9, LH = 12, RFT = 15, LFT = 18, RE = 21, LE = 22, N = 23;
    static final float ELBOW = 4.6F, KNEE = 6;

    /** A part that can bend in the middle. */
    public interface Bendy {
        void cursed$bend(float angle, float joint);
        float cursed$angle();
        float cursed$joint();
    }

    static Bendy bendy(ModelPart p) { return (Bendy) (Object) p; }

    /** Back to where Minecraft expects everything: it does not put these back itself. */
    public static void reset(PlayerModel<?> m) {
        for (ModelPart p : new ModelPart[]{m.rightArm, m.leftArm, m.rightLeg, m.leftLeg, m.rightSleeve, m.leftSleeve, m.rightPants, m.leftPants}) bendy(p).cursed$bend(0, 0);
        m.body.x = m.body.z = m.body.zRot = 0;
        m.head.x = m.head.z = m.head.zRot = 0;
        m.hat.x = m.hat.z = m.hat.zRot = 0;
        m.rightLeg.x = -1.9F;
        m.leftLeg.x = 1.9F;
        m.rightLeg.zRot = m.leftLeg.zRot = 0;
    }

    private static Matrix3f ry(float d) { return new Matrix3f().rotateY(d * Mth.DEG_TO_RAD); }

    /** v: the channels. w: how much of it shows. legs: how much of that reaches the legs. */
    static void apply(PlayerModel<?> m, float[] v, float w, float legs, float headYaw, float headPitch, float aim) {
        Vector3f h = new Vector3f(0, 12, 0), root = new Vector3f(-v[RS], -v[RU], -v[RF]).mul(legs);
        Matrix3f pelvis = ry(v[HY] * legs), spine = new Matrix3f(pelvis).rotateY(v[LY] * Mth.DEG_TO_RAD).rotateX((v[LP] * (0.55F + 0.45F * legs) + aim * 0.35F) * Mth.DEG_TO_RAD).rotateZ(-v[LR] * Mth.DEG_TO_RAD);
        Vector3f hip = new Vector3f(h).add(root), neck = spine.transform(new Vector3f(h).negate()).add(hip);
        put(m.body, spine, neck, w);
        put(m.head, new Matrix3f().rotateY((v[HW] + headYaw) * Mth.DEG_TO_RAD).rotateX((v[HP] + headPitch) * Mth.DEG_TO_RAD), neck, w);
        for (int s = -1; s <= 1; s += 2) {
            int k = s < 0 ? RH : LH;
            Vector3f shoulder = spine.transform(new Vector3f(s * 5F, 2, 0).sub(h)).add(hip), t = new Vector3f(-v[k], 24 - v[k + 1], -v[k + 2]).add(root);
            if (aim != 0) t.sub(shoulder).rotateX(aim * 0.6F * Mth.DEG_TO_RAD).add(shoulder);
            float e = v[s < 0 ? RE : LE] * Mth.DEG_TO_RAD;
            limb(s < 0 ? m.rightArm : m.leftArm, shoulder, t, ELBOW, 5.4F, spine.transform(new Vector3f(s * Mth.sin(e), Mth.cos(e), 0.55F)).normalize(), -1, w);
            if (legs < 0.01F) continue;
            k = s < 0 ? RFT : LFT;
            Vector3f at = pelvis.transform(new Vector3f(s * 1.95F, 0, 0)).add(hip);
            limb(s < 0 ? m.rightLeg : m.leftLeg, at, new Vector3f(-v[k], 24 - v[k + 1], -v[k + 2]), KNEE, 6, pelvis.transform(new Vector3f(s * 0.18F, -0.25F, -1)).normalize(), 1, w * legs);
        }
        copy(m.leftArm, m.leftSleeve);
        copy(m.rightArm, m.rightSleeve);
        copy(m.leftLeg, m.leftPants);
        copy(m.rightLeg, m.rightPants);
        copy(m.body, m.jacket);
        copy(m.head, m.hat);
    }

    private static void copy(ModelPart a, ModelPart b) { b.copyFrom(a); }

    private static void limb(ModelPart p, Vector3f from, Vector3f to, float a, float b, Vector3f pole, int sign, float w) {
        Vector3f d = new Vector3f(to).sub(from);
        float l = Mth.clamp(d.length(), Math.abs(a - b) + 0.3F, a + b - 0.02F);
        if (d.lengthSquared() < 1e-8F) d.set(0, 1, 0);
        d.normalize();
        Vector3f x = new Vector3f(pole).cross(d);
        if (x.lengthSquared() < 1e-8F) x.set(1, 0, 0);
        x.normalize().mul(sign);                                                 // an elbow folds forward, a knee folds back
        float up = (float) Math.acos(Mth.clamp((a * a + l * l - b * b) / (2 * a * l), -1, 1)), bend = Mth.PI - (float) Math.acos(Mth.clamp((a * a + b * b - l * l) / (2 * a * b), -1, 1));
        Vector3f out = new Vector3f(d).mul(-pole.dot(d)).add(pole);
        if (out.lengthSquared() < 1e-8F) out.set(0, 0, 1);
        out.normalize();
        Vector3f y = new Vector3f(d).mul(Mth.cos(up)).add(out.mul(Mth.sin(up))), z = new Vector3f(x).cross(y);
        put(p, new Matrix3f(x, y, z), from, w);
        bendy(p).cursed$bend(sign * bend * w, a);
    }

    private static void put(ModelPart p, Matrix3f r, Vector3f at, float w) {
        if (w < 0.999F) {
            Quaternionf q = new Quaternionf().rotationZYX(p.zRot, p.yRot, p.xRot).slerp(new Quaternionf().setFromNormalized(r), w);
            r = new Matrix3f().rotation(q);
            at = new Vector3f(p.x, p.y, p.z).lerp(at, w);
        }
        Vector3f e = r.getEulerAnglesZYX(new Vector3f());
        p.setRotation(e.x, e.y, e.z);
        p.setPos(at.x, at.y, at.z);
    }
}
