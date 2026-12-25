package com.messickmedia.cursed.client;

import java.util.ArrayList;
import java.util.List;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.util.Mth;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

import com.messickmedia.cursed.Net;
import com.messickmedia.cursed.Shadows;

/** The shadows that come for one thing and are gone: each does its piece on the ticks the server counts. */
final class Menagerie {
    private Menagerie() {}

    private record Act(int start, int cue, int kind, Vec3 at, float yaw, float b, float c, int life, int seed) {}

    private static final List<Act> ACTS = new ArrayList<>();

    static boolean none() { return ACTS.isEmpty(); }
    static void cue(Net.Cue q, Vec3 at, int now) { ACTS.add(new Act(now, q.kind(), q.id(), at, q.a(), q.b(), q.c(), q.n(), q.color())); }
    static void tick(int now) { ACTS.removeIf(a -> now - a.start > a.life); }
    static void clear() { ACTS.clear(); }

    private static float ss(float a, float b, float x) { return Pipeline.ss(a, b, x); }

    private static double floor(double x, double z, double near) {
        double y = Minecraft.getInstance().level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Mth.floor(x), Mth.floor(z));
        return Math.abs(y - near) > 4 ? near : y;
    }

    /** Feet on the ground at a place, the way a mob stands. */
    private static void stand(PoseStack ps, Vec3 cam, Vec3 p, float yaw, float pitch, float size) {
        Beasts.stand(ps, p.x - cam.x, p.y - cam.y, p.z - cam.z, yaw, pitch, 0, size);
        ps.translate(0, -1.5, 0);
    }

    static void world(PoseStack ps, MultiBufferSource.BufferSource b, Vec3 cam, float now) {
        for (Act a : ACTS) {
            float t = now - a.start;
            if (t < 0) continue;
            if (a.cue == Net.BOLTS) bolts(ps, b, cam, a, t);
            else if (a.cue == Net.SPIKES) spikes(ps, b, cam, a, t);
            else switch (a.kind) {
                case Shadows.B_OWL -> owl(ps, b, cam, a, t);
                case Shadows.B_OX -> ox(ps, b, cam, a, t);
                case Shadows.B_ELEPHANT -> elephant(ps, b, cam, a, t);
                case Shadows.B_TOAD -> toad(ps, b, cam, a, t);
                case Shadows.B_DEER -> deer(ps, b, cam, a, t);
                default -> rabbits(ps, b, cam, a, t);
            }
        }
    }

    private static void legs(BoxModel.Kit k, float w, float much, float knee, boolean gallop) {
        String[] n = {"fr", "fl", "br", "bl"};
        float[] ph = gallop ? new float[]{0, 0.5F, Mth.PI + 0.4F, Mth.PI + 0.9F} : new float[]{0, Mth.PI, Mth.PI, 0};
        for (int i = 0; i < 4; i++) {
            BoxModel.turn(k.p.get(n[i]), Mth.sin(w + ph[i]) * much, 0, 0);
            BoxModel.turn(k.p.get(n[i] + "2"), Math.max(0, (i < 2 ? 1 : -1) * Mth.cos(w + ph[i])) * (i < 2 ? knee : -knee), 0, 0);
        }
    }

    // ---------------------------------------------------------------- the storm bird
    private static void owl(PoseStack ps, MultiBufferSource.BufferSource b, Vec3 cam, Act a, float t) {
        BoxModel.Kit k = BoxModel.Kit.of("owl");
        Vec3 f = Vec3.directionFromRotation(0, a.yaw);
        double[] p = Shadows.owlAt(t, a.b, a.c), q = Shadows.owlAt(t + 0.4, a.b, a.c), o = Shadows.owlAt(Math.max(0, t - 0.4), a.b, a.c);
        float pitch = (float) -Math.toDegrees(Math.atan2(q[1] - o[1], Math.max(0.01, q[0] - o[0]))), dive = ss(10, 14, t) * (1 - ss(17, 20, t)), flap = (1 - dive) * Mth.sin(t * 0.85F);
        Vec3 at = a.at.add(f.scale(p[0])).add(0, p[1] + 0.8, 0);
        float z = 1.75F * Mth.clamp(t / 4, 0, 1) * (1 - ss(a.life - 7, a.life, t));
        k.rest();
        for (int i = -1; i <= 1; i += 2) {
            String s = i < 0 ? "R" : "L";
            BoxModel.turn(k.p.get("wing" + s), 0, -i * dive * 44, i * (flap * 46 - dive * 24));
            BoxModel.turn(k.p.get("wing2" + s), 0, -i * dive * 30, i * ((1 - dive) * Mth.sin(t * 0.85F - 0.9F) * 40 + dive * 14));
            BoxModel.turn(k.p.get("claw" + s), 60 - 96 * ss(14, 18, t) * (1 - ss(19, 23, t)), 0, 0);
        }
        BoxModel.turn(k.p.get("tail"), -flap * 12 + dive * 10, 0, 0);
        BoxModel.turn(k.p.get("head"), Mth.clamp(-pitch * 0.4F, -30, 30), 0, 0);
        Beasts.stand(ps, at.x - cam.x, at.y - cam.y, at.z - cam.z, a.yaw, Mth.clamp(pitch, -70, 75), 0, z);
        k.draw("body", ps, b, Beasts.light(at), -1, true);
        ps.popPose();
        k.flush(b);
        if (t > 9 && t < 24) for (int i = 0; i < 4; i++) {                                           // it carries the storm with it
            Vec3 x = at.add((Beasts.hash(i + (int) t * 7) - 0.5) * 3.4, (Beasts.hash(i + (int) t * 11) - 0.5) * 1.6, (Beasts.hash(i + (int) t * 13) - 0.5) * 3.4);
            bolt(ps, b, cam, at, x, a.seed + i + (int) t * 5, 3, 0.45F);
        }
    }

    /** A crooked line of light from one place to another, new every tick. */
    private static void bolt(PoseStack ps, MultiBufferSource.BufferSource b, Vec3 cam, Vec3 from, Vec3 to, int seed, int n, float thick) {
        BoxModel.Kit k = BoxModel.Kit.of("shade");
        Vec3 last = from;
        double wide = from.distanceTo(to) * 0.13;
        for (int i = 1; i <= n; i++) {
            Vec3 next = from.lerp(to, i / (double) n);
            if (i < n) next = next.add((Beasts.hash(seed + i * 3) - 0.5) * 2 * wide, (Beasts.hash(seed + i * 5) - 0.5) * wide, (Beasts.hash(seed + i * 7) - 0.5) * 2 * wide);
            Vec3 d = next.subtract(last), c = last.add(next).scale(0.5);
            k.rest();
            Beasts.stand(ps, c.x - cam.x, c.y - cam.y, c.z - cam.z, (float) Math.toDegrees(Math.atan2(-d.x, d.z)), (float) -Math.toDegrees(Math.atan2(d.y, d.horizontalDistance())), 0, 1);
            ps.scale(thick, thick, (float) d.length() * 1.06F);
            k.draw("spark", ps, b, 15728880, -1, true);
            ps.popPose();
            last = next;
        }
    }

    private static void bolts(PoseStack ps, MultiBufferSource.BufferSource b, Vec3 cam, Act a, float t) {
        float fade = 1 - ss(3, a.life, t);
        int beat = a.seed + (int) (t / 2) * 31;
        for (int i = 0; i < 3; i++) if (t < 6 || (int) t % 3 != 0) bolt(ps, b, cam, a.at.add((Beasts.hash(beat + i) - 0.5) * 3, a.yaw, (Beasts.hash(beat + i + 9) - 0.5) * 3), a.at.add((Beasts.hash(beat + i + 4) - 0.5) * 1.2, 0, (Beasts.hash(beat + i + 5) - 0.5) * 1.2), beat + i * 17, 7, (i == 0 ? 1.5F : 0.8F) * fade);
        for (int i = 0; i < 7; i++) {                                                               // along the ground, away from where it struck
            float w = i * 0.9F + Beasts.hash(beat + i) * 0.7F, r = a.b * (0.5F + 0.5F * Beasts.hash(beat + i + 20)) * Math.min(1, t / 3);
            bolt(ps, b, cam, a.at.add(0, 0.25, 0), a.at.add(Mth.cos(w) * r, 0.15 + 0.5 * Beasts.hash(beat + i + 30), Mth.sin(w) * r), beat + i * 13, 4, 0.55F * fade);
        }
    }

    // ---------------------------------------------------------------- straight ahead
    private static void ox(PoseStack ps, MultiBufferSource.BufferSource b, Vec3 cam, Act a, float t) {
        BoxModel.Kit k = BoxModel.Kit.of("ox");
        Vec3 f = Vec3.directionFromRotation(0, a.yaw);
        double x = Math.min(Shadows.OX_FAR, Shadows.oxAt(t));
        float up = 1 - (1 - Mth.clamp(t / 6, 0, 1)) * (1 - Mth.clamp(t / 6, 0, 1)), gone = ss(a.life - 8, a.life, t), paw = ss(5, 7, t) * (1 - ss(9, 11, t)), run = ss(10, 13, t), w = (float) x * 0.85F;
        Vec3 at = a.at.add(f.scale(x));
        at = new Vec3(at.x, floor(at.x, at.z, a.at.y) - 2.8 * (1 - up) - 3 * gone * gone + run * 0.16 * Math.abs(Mth.sin(w)), at.z);
        k.rest();
        legs(k, w, 50 * run, 56 * run, true);
        BoxModel.turn(k.p.get("fr"), paw * -40 * Mth.sin(t * 2.4F), 0, 0);
        BoxModel.turn(k.p.get("body"), run * Mth.sin(w + 0.7F) * 7 + paw * 4, 0, 0);
        BoxModel.turn(k.p.get("neck"), paw * 16 + run * 26, 0, 0);
        BoxModel.turn(k.p.get("head"), paw * 14 + run * 4 + Mth.sin(t * 0.6F) * 3 * (1 - run), 0, 0);
        BoxModel.turn(k.p.get("tail"), run * 44, Mth.sin(t * 0.5F) * 16, 0);
        stand(ps, cam, at, a.yaw, 0, 1.25F);
        k.draw("body", ps, b, Beasts.light(at.add(0, 1.2, 0)), -1, true);
        ps.popPose();
        k.flush(b);
    }

    // ---------------------------------------------------------------- out of the sky
    private static void elephant(PoseStack ps, MultiBufferSource.BufferSource b, Vec3 cam, Act a, float t) {
        BoxModel.Kit k = BoxModel.Kit.of("elephant");
        float fall = Mth.clamp(t / 9, 0, 1), hit = t < 9 ? 0 : Mth.sin(Mth.clamp((t - 9) / 6, 0, 1) * Mth.PI), gone = ss(a.life - 12, a.life, t), rear = ss(14, 19, t) * (1 - ss(34, 40, t));
        Vec3 f = Vec3.directionFromRotation(0, a.yaw), at = a.at.add(0, 10.5 * (1 - fall * fall) - 6 * gone * gone, 0);
        k.rest();
        for (String s : new String[]{"fr", "fl", "br", "bl"}) {
            boolean front = s.charAt(0) == 'f';
            BoxModel.turn(k.p.get(s), (1 - fall) * (front ? -34 : 30) + hit * (front ? -16 : 16), 0, 0);
            BoxModel.turn(k.p.get(s + "2"), (1 - fall) * (front ? 26 : -24) + hit * (front ? 30 : -30), 0, 0);
        }
        k.p.get("body").y += hit * 4;
        BoxModel.turn(k.p.get("neck"), hit * 14 - rear * 16, 0, 0);
        BoxModel.turn(k.p.get("head"), hit * 10 - rear * 14, 0, Mth.sin(t * 0.3F) * 3);
        float shake = Mth.sin(t * 1.9F) * 4 * rear;
        BoxModel.turn(k.p.get("trunk"), -64 * rear + 20 * hit + Mth.sin(t * 0.14F) * 6, 0, shake);
        BoxModel.turn(k.p.get("trunk2"), -20 * rear + Mth.sin(t * 0.14F - 1) * 8, 0, shake);
        BoxModel.turn(k.p.get("trunk3"), 24 * rear + Mth.sin(t * 0.14F - 2) * 10, 0, 0);
        for (int i = -1; i <= 1; i += 2) BoxModel.turn(k.p.get("ear" + (i < 0 ? "R" : "L")), 0, -i * ((1 - fall) * 60 + 18 * Mth.sin(t * 0.35F) + rear * 26), 0);
        BoxModel.turn(k.p.get("tail"), Mth.sin(t * 0.2F) * 8, Mth.sin(t * 0.3F) * 18, 0);
        stand(ps, cam, at, a.yaw, 0, 2.05F);
        ps.scale(1 + 0.10F * hit, 1 - 0.12F * hit, 1 + 0.10F * hit);
        k.draw("body", ps, b, Beasts.light(a.at.add(0, 2, 0)), -1, true);
        ps.popPose();
        k.flush(b);
        if (t < 20 || t > 46) return;
        int n = Settings.low() ? 26 : 60;                                                           // the water it brought
        Vec3 side = new Vec3(-f.z, 0, f.x), from = a.at.add(f.scale(5.4)).add(0, 4.4, 0);
        for (int i = 0; i < n; i++) {
            float u = Mth.frac(i / (float) n + t * 0.075F), born = t - u / 0.075F, spread = (Beasts.hash(i) - 0.5F) * 2 * u * 3.2F;
            if (born < 20 || born > 36) continue;
            Vec3 p = from.add(f.scale(9.5 * u)).add(side.scale(spread)).add(0, 1.6 * u - 6.4 * u * u + (Beasts.hash(i + 40) - 0.5) * 0.8, 0);
            float z = 0.34F + 0.42F * u;
            Water.cube(ps, b, cam, p.x, Math.max(p.y, a.at.y + 0.15), p.z, a.yaw + i * 30, u * 70, i * 20, z, z, z, i % 5 == 0, Beasts.light(a.at.add(0, 2, 0)));
        }
    }

    // ---------------------------------------------------------------- the tongue
    private static void toad(PoseStack ps, MultiBufferSource.BufferSource b, Vec3 cam, Act a, float t) {
        BoxModel.Kit k = BoxModel.Kit.of("toad");
        float up = 1 - (1 - Mth.clamp(t / 6, 0, 1)) * (1 - Mth.clamp(t / 6, 0, 1)), gone = ss(a.life - 9, a.life, t), open = ss(7, 10, t) * (1 - ss(21, 24, t)), out = ss(9, 13, t) * (1 - ss(14, 21, t));
        Vec3 at = a.at.add(0, -2.2 * (1 - up) - 2.2 * gone, 0);
        int light = Beasts.light(a.at.add(0, 1, 0));
        k.rest();
        BoxModel.turn(k.p.get("body"), -10 * open + 14 * ss(4, 6, t) * (1 - ss(6, 8, t)), 0, 0);
        BoxModel.turn(k.p.get("head"), -22 * open, 0, 0);
        BoxModel.turn(k.p.get("jaw"), 40 * open + Math.max(0, Mth.sin(t * 0.5F)) * 4, 0, 0);
        for (String s : new String[]{"R", "L"}) BoxModel.turn(k.p.get("leg" + s), -10 * open, 0, 0);
        stand(ps, cam, at, a.yaw, 0, 1.25F);
        k.draw("body", ps, b, light, -1, true);
        ps.popPose();
        if (out > 0.02F) {
            Vec3 f = Vec3.directionFromRotation(0, a.yaw), mouth = a.at.add(f.scale(1.0)).add(0, 1.0, 0), end = a.at.add(f.scale(a.b)).add(0, 0.9 + a.c, 0), d = end.subtract(mouth).scale(out);
            float len = (float) d.length(), yaw = (float) Math.toDegrees(Math.atan2(-d.x, d.z)), pitch = (float) -Math.toDegrees(Math.atan2(d.y, d.horizontalDistance()));
            int n = Math.max(1, Mth.ceil(len / 1.2F));
            for (int i = 0; i < n; i++) {
                Vec3 p = mouth.add(d.scale(i / (double) n));
                float sag = Mth.sin(i / (float) n * Mth.PI) * 0.18F * Mth.sin(t * 1.6F);
                k.rest();
                Beasts.stand(ps, p.x - cam.x, p.y + sag - cam.y, p.z - cam.z, yaw, pitch, 0, 1.2F);
                ps.scale(1, 1, len / n / 1.2F * 1.04F);
                k.draw("tongue", ps, b, light, -1, false);
                ps.popPose();
            }
            k.rest();
            Vec3 p = mouth.add(d);
            Beasts.stand(ps, p.x - cam.x, p.y - cam.y, p.z - cam.z, yaw, pitch, 0, 1.3F);
            k.draw("tip", ps, b, light, -1, false);
            ps.popPose();
        }
        k.flush(b);
    }

    // ---------------------------------------------------------------- the one that mends
    private static void deer(PoseStack ps, MultiBufferSource.BufferSource b, Vec3 cam, Act a, float t) {
        BoxModel.Kit k = BoxModel.Kit.of("deer");
        float up = 1 - (1 - Mth.clamp(t / 9, 0, 1)) * (1 - Mth.clamp(t / 9, 0, 1)), gone = ss(a.life - 12, a.life, t), bow = ss(10, 18, t) * (1 - ss(a.life - 26, a.life - 16, t));
        Vec3 at = a.at.add(0, -3 * (1 - up) - 3 * gone, 0);
        int light = Beasts.light(a.at.add(0, 1.4, 0));
        k.rest();
        BoxModel.turn(k.p.get("neck"), bow * 26 + Mth.sin(t * 0.08F) * 3, Mth.sin(t * 0.05F) * 10, 0);
        BoxModel.turn(k.p.get("head"), bow * 8, 0, Mth.sin(t * 0.06F) * 4);
        BoxModel.turn(k.p.get("tail"), Mth.sin(t * 0.7F) * 10, 0, 0);
        BoxModel.turn(k.p.get("fr"), -16 * bow * Math.max(0, Mth.sin(t * 0.10F)), 0, 0);
        BoxModel.turn(k.p.get("fr2"), 26 * bow * Math.max(0, Mth.sin(t * 0.10F)), 0, 0);
        stand(ps, cam, at, a.yaw, 0, 1.35F);
        k.draw("body", ps, b, light, -1, true);
        ps.popPose();
        k.flush(b);
        for (int i = 0; i < 34; i++) {                                                              // small lights rising through everybody near it
            float u = Mth.frac(i * 0.137F + t * 0.016F), r = 0.8F + 4.8F * Beasts.hash(i), w = i * 2.4F + t * 0.02F, z = 0.13F * Mth.sin(u * Mth.PI) * bow;
            if (z < 0.015F) continue;
            double x = a.at.x + Mth.cos(w) * r, y = a.at.z + Mth.sin(w) * r;
            Water.cube(ps, b, cam, x, floor(x, y, a.at.y) + 0.1 + u * 2.6, y, t * 6 + i * 40, 0, 0, z, z, z, true, 15728880);
        }
    }

    // ---------------------------------------------------------------- too many to count
    private static void rabbits(PoseStack ps, MultiBufferSource.BufferSource b, Vec3 cam, Act a, float t) {
        BoxModel.Kit k = BoxModel.Kit.of("rabbit");
        int n = Settings.low() ? 26 : 62;
        for (int i = 0; i < n; i++) {
            float born = Beasts.hash(i) * 12, q = t - born;
            if (q < 0) continue;
            float w = i * 2.39996F + 0.5F * Beasts.hash(i + 70), fast = 0.13F + 0.11F * Beasts.hash(i + 30), pace = 0.55F + 0.2F * Beasts.hash(i + 11), hop = Math.abs(Mth.sin(q * pace * 0.8F + i)), curl = 0.035F * (Beasts.hash(i + 90) - 0.5F);
            float r = 0.4F + q * fast, ang = w + q * curl, gone = ss(a.life - 12 - 14 * Beasts.hash(i + 5), a.life - 14 * Beasts.hash(i + 5), t), dir = Mth.cos(q * pace * 0.8F + i);
            double x = a.at.x + Mth.cos(ang) * r, z = a.at.z + Mth.sin(ang) * r;
            float yaw = (float) Math.toDegrees(ang) - 90, up = Mth.clamp(q / 4, 0, 1);
            Vec3 p = new Vec3(x, floor(x, z, a.at.y) + hop * (0.42 + 0.35 * Beasts.hash(i + 44)) - 0.9 * (1 - up) - 0.9 * gone, z);
            k.rest();
            BoxModel.turn(k.p.get("hind"), hop * 50, 0, 0);
            BoxModel.turn(k.p.get("fore"), hop * -44, 0, 0);
            BoxModel.turn(k.p.get("head"), dir * 10, 0, 0);
            stand(ps, cam, p, yaw, Math.signum(Mth.sin(q * pace * 0.8F + i)) * dir * -20, 0.85F + 0.35F * Beasts.hash(i + 21));
            k.draw("body", ps, b, Beasts.light(p.add(0, 0.4, 0)), i % 9 == 0 ? 0xFF4A5268 : -1, false);
            ps.popPose();
        }
        k.flush(b);
    }

    /** The floor of the garden, sharpened. */
    private static void spikes(PoseStack ps, MultiBufferSource.BufferSource b, Vec3 cam, Act a, float t) {
        BoxModel.Kit k = BoxModel.Kit.of("shade");
        float up = Mth.clamp(t / 3, 0, 1) * (1 - ss(9, a.life, t));
        for (int i = 0; i < 9; i++) {
            float w = i * 2.4F, r = i == 0 ? 0 : 0.35F + 0.75F * Beasts.hash(a.seed + i), h = (i == 0 ? 3.0F : 1.2F + 1.5F * Beasts.hash(a.seed + i + 9)) * up, lean = i == 0 ? 0 : 16 + 12 * Beasts.hash(i);
            for (int j = 0; j < 4; j++) {
                float s = 1.6F * (1 - j * 0.23F);
                double y = h * (j + 0.5) / 4, out = r + y * Math.tan(Math.toRadians(lean)) * 0.5;
                k.rest();
                Beasts.stand(ps, a.at.x + Mth.cos(w) * out - cam.x, a.at.y + y - cam.y, a.at.z + Mth.sin(w) * out - cam.z, (float) Math.toDegrees(w) + 90, 0, 0, s);
                ps.scale(1, h, 1);
                k.draw("drop", ps, b, 15728640, j == 3 ? 0xFF9FB0F0 : 0xFF55608A, false);
                ps.popPose();
            }
        }
    }
}
