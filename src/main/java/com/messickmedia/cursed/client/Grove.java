package com.messickmedia.cursed.client;

import java.util.ArrayList;
import java.util.List;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

import com.messickmedia.cursed.Net;
import com.messickmedia.cursed.Plants;

import static com.messickmedia.cursed.client.Vows.h;
import static com.messickmedia.cursed.client.Vows.piece;
import static com.messickmedia.cursed.client.Vows.pt;
import static com.messickmedia.cursed.client.Vows.ss;
import static com.messickmedia.cursed.client.Vows.who;

/** What Hanami makes: wood that moves like something alive, and flowers. */
final class Grove {
    private Grove() {}

    private static final List<Vows.Act> ACTS = new ArrayList<>();

    static boolean none() { return ACTS.isEmpty(); }
    static void cue(Net.Cue q, Vec3 at, int now) { ACTS.add(new Vows.Act(now, q.id(), at, q.a(), q.b(), q.c(), q.n(), q.color())); }
    static void tick(int now) { ACTS.removeIf(a -> now - a.start() > a.life() || a.kind() == Plants.B_LATCH && who(a.id()) == null && now - a.start() > 5); }
    static void clear() { ACTS.clear(); }

    static void world(PoseStack ps, MultiBufferSource.BufferSource b, Vec3 cam, float now) {
        for (Vows.Act a : ACTS) {
            float t = now - a.start();
            if (t < 0 || a.at().distanceToSqr(cam) > 72 * 72) continue;
            switch (a.kind()) {
                case Plants.B_BALL -> ball(ps, b, cam, a, t);
                case Plants.B_ROOTS -> roots(ps, b, cam, a, t);
                case Plants.B_FLOWERS -> flowers(ps, b, cam, a, t, Settings.low() ? 60 : 150);
                case Plants.B_RIDE -> ride(ps, b, cam, a, t);
                case Plants.B_BLOOM -> bloom(ps, b, cam, a, t);
                case Plants.B_LATCH -> latch(ps, b, cam, a, t);
                case Plants.B_SEA -> sea(ps, b, cam, a, t);
                default -> thicket(ps, b, cam, a.at(), a.a(), t, a.life(), a.id(), 1.15F);
            }
        }
        if (!ACTS.isEmpty()) {
            BoxModel.Kit.of("plant").flush(b);
            BoxModel.Kit.of("light").flush(b);
        }
    }

    private static double floor(double x, double z, double near) {
        double y = Minecraft.getInstance().level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Mth.floor(x), Mth.floor(z));
        return Math.abs(y - near) > 4 ? near : y;
    }

    /** A root that comes up, bends over, and ends in a point. up: how much of it is out. */
    private static void horn(PoseStack ps, MultiBufferSource b, Vec3 cam, Vec3 at, float yaw, float from, float to, int n, float size, float up, int seed) {
        if (up < 0.02F) return;
        BoxModel.Kit k = BoxModel.Kit.of("plant");
        k.rest();
        Vec3 p = at.add(0, -0.4, 0);
        int light = Beasts.light(at.add(0, 1, 0));
        float whole = n * up;
        for (int i = 0; i <= n; i++) {
            float have = Mth.clamp(whole - i + 1, 0, 1);
            if (have < 0.05F) break;
            float u = i / (float) n, z = size * (1 - 0.62F * u), pitch = -Mth.lerp(u, from, to), len = z * 0.88F;
            Vec3 d = Vec3.directionFromRotation(pitch, yaw + (h(seed + i) - 0.5F) * 34 * u);
            boolean last = i == n || whole - i < 1;                                                // the point is always in front
            piece(ps, b, cam, k, last ? "tip" : i % 2 == 0 ? "root" : "thorn", p.add(d.scale(len * 0.5 * have)), Vows.yaw(d), pitch, seed * 40 + i * 50, z * (i % 2 == 1 && !last ? 1.35F : 1), z * (i % 2 == 1 && !last ? 1.35F : 1), z * (0.35F + 0.65F * have), light, -1, false);
            if (last) break;
            p = p.add(d.scale(len));
        }
    }

    private static void thicket(PoseStack ps, MultiBufferSource b, Vec3 cam, Vec3 at, float yaw, float t, float life, int seed, float size) {
        float up = (1 - (float) Math.pow(1 - Mth.clamp(t / 4.5F, 0, 1), 3)) * (1 - ss(life - 12, life, t));
        for (int i = 0; i < 4; i++) {
            float w = i * 97 + h(seed + i) * 50, r = i == 0 ? 0 : 0.55F;
            horn(ps, b, cam, at.add(Vec3.directionFromRotation(0, w + 180).scale(r)), i == 0 ? yaw : w, i == 0 ? 88 : 72, i == 0 ? 52 : 12, i == 0 ? 4 : 3, size * (i == 0 ? 1.15F : 0.8F), up, seed + i * 11);
        }
    }

    // ---------------------------------------------------------------- the ball
    private static void ball(PoseStack ps, MultiBufferSource b, Vec3 cam, Vows.Act a, float t) {
        Vec3 f = Vec3.directionFromRotation(0, a.a()), v = f.scale(a.b()).add(0, a.c(), 0);
        double far = v.length();
        int land = Plants.LOOSE + (int) Math.ceil(far / 1.25);
        Vec3 p = a.at();
        if (t < Plants.LOOSE && who(a.id()) instanceof Entity e) p = e.getEyePosition(pt()).add(0, 0.5, 0).add(Vec3.directionFromRotation(0, e.getViewYRot(pt())).scale(1.0));
        else p = p.add(v.normalize().scale(Math.min(far, Plants.flown(t))));
        float grow = ss(0, 6, t), q = t - land, out = q < 0 ? 0 : (1 - (float) Math.pow(1 - Mth.clamp(q / 3, 0, 1), 3)) * (1 - ss(16, 24, q)), z = 0.95F * grow * (q > 0 ? 1 + 0.12F * Mth.sin(Mth.clamp(q / 4, 0, 1) * Mth.PI) : 1) * (1 - ss(18, 26, q));
        if (z < 0.03F) return;
        BoxModel.Kit k = BoxModel.Kit.of("plant");
        k.rest();
        int light = Beasts.light(p);
        float roll = q > 0 ? land * 24 : t * 24;
        piece(ps, b, cam, k, "ball", p, a.a(), roll, 0, z, z, z, light, -1, false);
        int n = Settings.low() ? 14 : 26;
        for (int i = 0; i < n; i++) {                                                               // short thorns while it flies, long ones when it stops
            float y = 1 - 2 * (i + 0.5F) / n, r = Mth.sqrt(1 - y * y), w = i * 2.4F + (q > 0 ? 0 : t * 0.4F);
            Vec3 d = new Vec3(Mth.cos(w) * r, y, Mth.sin(w) * r);
            float len = 0.45F * grow + 2.3F * out * (0.75F + 0.5F * h(i));
            piece(ps, b, cam, k, "spike", p.add(d.scale(0.42 * z + len * 0.46)), Vows.yaw(d), Vows.pitch(d), i * 50, 0.85F * (0.6F + 0.7F * out), 0.85F * (0.6F + 0.7F * out), len, light, -1, false);
        }
    }

    // ---------------------------------------------------------------- roots
    private static void roots(PoseStack ps, MultiBufferSource b, Vec3 cam, Vows.Act a, float t) {
        Vec3 f = Vec3.directionFromRotation(0, a.a()), s = new Vec3(-f.z, 0, f.x);
        BoxModel.Kit k = BoxModel.Kit.of("plant");
        for (int i = 0; i * 0.95 < a.b(); i++) {                                                     // the ground lifts first
            double x = i * 0.95, wave = Math.sin(i * 0.9 + a.id()) * 0.5;
            float q = t - (float) (x / 1.3), up = ss(0, 3, q) * (1 - ss(a.life() - 12, a.life() - 2, t));
            if (up < 0.02F) continue;
            Vec3 p = a.at().add(f.scale(x)).add(s.scale(wave));
            k.rest();
            piece(ps, b, cam, k, i % 3 == 1 ? "thorn" : "root", new Vec3(p.x, floor(p.x, p.z, a.at().y) - 0.42 + 0.46 * up, p.z), a.a() + (float) Math.cos(i * 0.9 + a.id()) * -26, (h(i) - 0.5F) * 16, i * 47, 1.5F, 1.5F, 1.15F, Beasts.light(p.add(0, 1, 0)), -1, false);
        }
        for (int i = 0; i < 7; i++) {
            double x = 1.6 + i * 2.5;
            if (x > a.b()) break;
            Vec3 p = a.at().add(f.scale(x));
            p = new Vec3(p.x, floor(p.x, p.z, a.at().y), p.z);
            float q = t - (float) (x / 1.3), up = q < 0 ? 0 : (1 - (float) Math.pow(1 - Mth.clamp(q / 5, 0, 1), 3)) * (1 - ss(a.life() - 14, a.life() - 1, t));
            for (int j = -1; j <= 1; j++) horn(ps, b, cam, p.add(s.scale(j * 0.75)), a.a() + j * (40 + 25 * h(a.id() + i)), j == 0 ? 80 : 74, j == 0 ? 30 : 8, j == 0 ? 5 : 3, j == 0 ? 1.55F : 1.0F, up, a.id() % 97 + i * 5 + j + 1);
        }
    }

    // ---------------------------------------------------------------- flowers
    private static final String[] KIND = {"flwa", "flwb", "flwc"};

    private static void flowers(PoseStack ps, MultiBufferSource b, Vec3 cam, Vows.Act a, float t, int n) {
        BoxModel.Kit k = BoxModel.Kit.of("plant");
        k.rest();
        int light = Beasts.light(a.at().add(0, 1, 0));
        for (int i = 0; i < n; i++) {
            float w = i * 2.39996F, r = a.b() * Mth.sqrt((i + 0.5F) / n), up = ss(r * 1.1F + h(i) * 4, r * 1.1F + 8 + h(i) * 4, t) * (1 - ss(a.life() - 14 - 8 * h(i + 7), a.life() - 4 * h(i + 7), t));
            if (up < 0.03F) continue;
            double x = a.at().x + Mth.cos(w) * r, z = a.at().z + Mth.sin(w) * r;
            float size = (0.85F + 0.75F * h(i + 3)) * up * ss(1.4F, 3.6F, (float) Math.hypot(x - cam.x, z - cam.z)), pop = t < r * 1.1F + 14 ? 1 + 0.25F * Mth.sin(up * Mth.PI) : 1, sway = Mth.sin(t * 0.09F + (float) x * 0.7F + (float) z * 0.5F) * 9;
            if (size < 0.05F) continue;
            piece(ps, b, cam, k, KIND[(int) (h(i + 21) * 3)], new Vec3(x, floor(x, z, a.at().y), z), h(i + 11) * 90, sway, sway * 0.5F, size, size * pop, size, light, -1, false);
        }
        int m = Settings.low() ? 10 : 34;
        for (int i = 0; i < m; i++) {                                                               // petals, going nowhere in particular
            float u = Mth.frac(i * 0.271F + t * 0.0085F), w = i * 2.4F + t * 0.012F, r = a.b() * (0.2F + 0.8F * h(i + 60)), z = 0.75F * Mth.sin(u * Mth.PI) * ss(8, 22, t) * (1 - ss(a.life() - 14, a.life(), t));
            if (z < 0.05F) continue;
            piece(ps, b, cam, k, i % 3 == 0 ? "fleckw" : "fleck", a.at().add(Mth.cos(w) * r + Mth.sin(t * 0.07F + i) * 0.5, 0.3 + u * 2.6, Mth.sin(w) * r), t * 5 + i * 50, t * 7 + i * 20, i * 30, z, z, z, light, -1, false);
        }
    }

    private static void sea(PoseStack ps, MultiBufferSource b, Vec3 cam, Vows.Act a, float t) {
        flowers(ps, b, cam, a, t, Settings.low() ? 170 : 430);
        for (int i = 0; i < 9; i++) {                                                               // old roots all round, arching over
            float w = i * 40 + 12 * h(i), up = ss(4 + i, 18 + i, t) * (1 - ss(a.life() - 16, a.life() - 2, t));
            horn(ps, b, cam, a.at().add(Vec3.directionFromRotation(0, w).scale(a.b() - 2.2 - 1.6 * h(i + 4))), w + 180 + 40 * (h(i + 9) - 0.5F), 86, 4, 7, 2.3F + 0.8F * h(i + 2), up, i * 13);
        }
    }

    // ---------------------------------------------------------------- carried
    private static void ride(PoseStack ps, MultiBufferSource b, Vec3 cam, Vows.Act a, float t) {
        Vec3 f = Vec3.directionFromRotation(0, a.a());
        BoxModel.Kit k = BoxModel.Kit.of("plant");
        float front = Mth.clamp((t + 0.6F) / Plants.RIDE_FOR, 0, 1), back = ss(26, a.life(), t);
        int n = Math.max(5, Mth.ceil(a.b() / 0.72));
        for (int i = 0; i <= n; i++) {
            float u = i / (float) n;
            if (u > front) break;
            double[] p = Plants.way(u, a.b(), a.c()), q = Plants.way(Math.min(1, u + 0.03), a.b(), a.c());
            Vec3 at = a.at().add(f.scale(p[0])).add(0, p[1] - 0.45 - 3.6 * back, 0);
            float pitch = (float) -Math.toDegrees(Math.atan2(q[1] - p[1], q[0] - p[0] + 0.001)), z = 1.75F - 0.5F * u;
            boolean tip = u + 1F / n > front;
            k.rest();
            piece(ps, b, cam, k, tip ? "tip" : i % 3 == 1 ? "thorn" : "root", at, a.a() + (float) Math.sin(i * 1.1) * 14, pitch, i * 40, z * (i % 3 == 1 && !tip ? 1.3F : 1), z * (i % 3 == 1 && !tip ? 1.3F : 1), 1.15F, Beasts.light(at.add(0, 1, 0)), -1, false);
            if (i % 2 == 0 && !tip) piece(ps, b, cam, k, "leafb", at.add(0, 0.25, 0), a.a() + (i % 4 == 0 ? 80 : -80), -24, 0, 0.8F, 0.8F, 0.8F, Beasts.light(at.add(0, 1, 0)), -1, false);
        }
    }

    // ---------------------------------------------------------------- the flower that looks back
    private static void bloom(PoseStack ps, MultiBufferSource b, Vec3 cam, Vows.Act a, float t) {
        Entity e = who(a.id());
        if (e == null) return;
        Vec3 d = e.getViewVector(pt()), o = e.getEyePosition(pt()).add(0, -0.35, 0).add(d.scale(1.35));
        if (t < Plants.GATHER) {
            Vows.gather(ps, b, cam, o, t, Plants.GATHER, 0.55F, "core", "gold");
            BoxModel.Kit k = BoxModel.Kit.of("plant");
            k.rest();
            for (int i = 0; i < (Settings.low() ? 10 : 26); i++) {                                 // it comes out of the grass, leaf by leaf
                float u = Mth.frac(i * 0.618F + t * 0.05F), w = i * 2.4F, r = 5 * (1 - u), z = 0.7F * Mth.sin(u * Mth.PI) * ss(1, 8, t);
                Vec3 p = e.getPosition(pt()).add(Mth.cos(w) * r, 0.1, Mth.sin(w) * r).lerp(o, u * u);
                if (z > 0.05F) piece(ps, b, cam, k, i % 2 == 0 ? "fleck" : "fleckw", p, t * 9 + i * 30, i * 40, t * 6, z, z, z, 15728880, -1, false);
            }
            return;
        }
        float q = t - Plants.GATHER, wide = 1.55F * (0.8F + 0.25F * a.a()) * ss(0, 2, q) * (1 - ss(17, a.life() - Plants.GATHER, q));
        if (wide > 0.05F) Vows.beam(ps, b, cam, o, d, Math.min(q * 9, Vows.reach(e, o, d, Plants.BLOOM_FAR)), wide, t, "gold");
    }

    private static void latch(PoseStack ps, MultiBufferSource b, Vec3 cam, Vows.Act a, float t) {
        if (!(who(a.id()) instanceof LivingEntity e) || !e.isAlive()) return;
        float in = ss(0, 5, t) * (1 - ss(a.life() - 8, a.life(), t)), y = Mth.lerp(pt(), e.yBodyRotO, e.yBodyRot), beat = 1 + 0.10F * Math.max(0, Mth.sin(t * 0.35F));
        if (in < 0.03F) return;
        BoxModel.Kit k = BoxModel.Kit.of("plant");
        k.rest();
        Vec3 c = e.getPosition(pt());
        int light = Beasts.light(c.add(0, 1, 0));
        for (int i = 0; i < 4; i++) {
            float w = y + new float[]{0, 95, 215, 300}[i];
            Vec3 d = Vec3.directionFromRotation(0, w), p = c.add(d.scale(a.c() * 0.52)).add(0, a.b() * new float[]{0.62F, 0.78F, 0.55F, 0.35F}[i], 0);
            float z = (1.05F + 0.25F * (i % 2)) * in * beat;
            piece(ps, b, cam, k, "bud", p, w, -10, i * 30, z, z, z, light, -1, true);
            float grown = ss(20 + i * 12, 60 + i * 12, t) * in;
            if (grown > 0.05F) piece(ps, b, cam, k, KIND[i % 3], p.add(d.scale(0.1)), w, 0, 0, 0.8F * grown, 0.8F * grown, 0.8F * grown, light, -1, false);
        }
    }
}
