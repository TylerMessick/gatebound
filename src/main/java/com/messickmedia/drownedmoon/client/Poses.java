package com.messickmedia.drownedmoon.client;

import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;

/** Body animation for each move: keyframes of joint angles in degrees. */
public final class Poses {
    private Poses() {}

    // time, body x/y, head x/y, right arm x/y/z, left arm x/y/z, right leg x, left leg x
    private static final float[][][] KEYS = {
            {},
            // 1 Crescent Cut: coil, rip across, rip back
            {{0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0}, {4, 10, 38, 0, -30, -115, 30, 40, -35, 20, -20, 22, -26}, {6, 14, -34, 0, 26, -70, -62, 0, 30, 0, -40, -28, 24},
                    {9, 14, 40, 0, -34, -100, 58, 20, 24, 0, -50, 24, -24}, {14, 10, 34, 0, -28, -78, 48, 20, 20, 0, -40, 18, -18}, {20, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0}},
            // 2 Tidebreaker: both hands high, hang, drive down
            {{0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0}, {8, -16, 0, -14, 0, -188, -18, 0, -188, 18, 0, 20, -24}, {12, -20, 0, -18, 0, -196, -18, 0, -196, 18, 0, 24, -28},
                    {13.5F, 34, 0, 6, 0, -34, -20, 0, -34, 20, 0, -46, 34}, {24, 30, 0, 2, 0, -28, -20, 0, -28, 20, 0, -42, 32}, {34, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0}},
            // 3 Undertow: low draw stance, gone
            {{0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0}, {3, 30, 34, -20, -30, -30, 0, -40, 30, 0, -10, 40, -44}, {5, 26, -40, -10, 34, -92, 40, 40, 34, 0, -20, -44, 40}, {15, 22, -34, -6, 28, -84, 40, 36, 30, 0, -16, -40, 36},
                    {30, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0}},
            // 4 sheathing
            {{0, 22, -34, -6, 28, -84, 40, 36, 30, 0, -16, -40, 36}, {4, 6, 20, 10, -14, -38, -44, 0, -30, 40, 0, -10, 10}, {10, 4, 18, 14, -12, -36, -46, 0, -32, 42, 0, -8, 8}, {18, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0}},
            // 5 the last cut: slow raise, one motion
            {{0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0}, {11, 6, 40, 0, -34, -96, 46, 30, -20, 0, -20, 20, -22}, {13.5F, 10, 44, 0, -38, -100, 52, 34, -20, 0, -20, 22, -24}, {15, 14, -44, 0, 36, -88, -66, 0, 34, 0, -30, -30, 28},
                    {34, 12, -40, 0, 32, -84, -60, 0, 30, 0, -28, -28, 26}, {44, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0}},
            // 6 the cut-in: hands close around the orb, then open
            {{0, 0, 0, 10, 0, -20, 0, 10, -20, 0, -10, 0, 0}, {12, 0, 0, 14, 0, -74, -34, 0, -74, 34, 0, 0, 0}, {30, 0, 0, 6, 0, -80, -38, 0, -80, 38, 0, 0, 0}, {45, 0, 0, 0, 0, -84, -30, 0, -84, 30, 0, 0, 0},
                    {48, -10, 0, -12, 0, -96, 44, 24, -96, -44, -24, 12, -14}, {80, -6, 0, -8, 0, -70, 40, 24, -70, -40, -24, 8, -10}, {104, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0}}};

    static float length(int pose) {
        float[][] k = KEYS[pose];
        return k[k.length - 1][0];
    }

    public static void apply(PlayerModel<?> m, LivingEntity e) {
        Fx.Pose p = Fx.POSES.get(e.getId());
        if (p == null) return;
        float t = Fx.now() - p.start();
        float[][] k = KEYS[p.pose()];
        int i = 0;
        while (i < k.length - 2 && k[i + 1][0] <= t) i++;
        float u = Mth.clamp((t - k[i][0]) / (k[i + 1][0] - k[i][0]), 0, 1);
        u = k[i + 1][0] - k[i][0] < 3.1F ? 1 - (1 - u) * (1 - u) * (1 - u) : u * u * (3 - 2 * u); // fast keys snap
        float[] v = new float[13];
        for (int j = 1; j < 13; j++) v[j] = (float) Math.toRadians(Mth.lerp(u, k[i][j], k[i + 1][j]));
        m.body.xRot = v[1];
        m.body.yRot = v[2];
        m.head.xRot = v[3] + v[1] * 0.4F;
        m.head.yRot = v[4] + v[2] * 0.6F;
        m.rightArm.xRot = v[5];
        m.rightArm.yRot = v[6];
        m.rightArm.zRot = v[7];
        m.leftArm.xRot = v[8];
        m.leftArm.yRot = v[9];
        m.leftArm.zRot = v[10];
        float s = Mth.sin(v[2]), c = Mth.cos(v[2]);
        m.rightArm.z = s * 5;
        m.rightArm.x = -c * 5;
        m.leftArm.z = -s * 5;
        m.leftArm.x = c * 5;
        m.rightLeg.xRot = v[11];
        m.leftLeg.xRot = v[12];
        m.rightLeg.z = m.leftLeg.z = Mth.sin(v[1]) * 11;
        m.rightLeg.y = m.leftLeg.y = 12 * Mth.cos(v[1]) + 0.1F;
        copy(m.leftArm, m.leftSleeve);
        copy(m.rightArm, m.rightSleeve);
        copy(m.leftLeg, m.leftPants);
        copy(m.rightLeg, m.rightPants);
        copy(m.body, m.jacket);
        copy(m.head, m.hat);
    }

    private static void copy(ModelPart from, ModelPart to) {
        to.copyFrom(from);
    }
}
