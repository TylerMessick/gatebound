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
import com.messickmedia.cursed.Tides;

/** Water in cubes: the wave, the jet, the shell, the undertow. */
final class Water {
    private Water() {}

    /** 1 while what floods the place is shadow, not water. */
    private static boolean dark;

    private record Flow(int start, int kind, int id, Vec3 at, float yaw, float len, int life) {}

    private static final List<Flow> FLOWS = new ArrayList<>();

    static boolean none() { return FLOWS.isEmpty(); }
    static void cue(Net.Cue q, Vec3 at, int now) { FLOWS.add(new Flow(now, q.kind(), q.id(), at, q.a(), q.c(), q.n())); }
    static void tick(int now) { FLOWS.removeIf(f -> now - f.start > f.life); }
    static void clear() { FLOWS.clear(); }

    static void cube(PoseStack ps, MultiBufferSource b, Vec3 cam, double x, double y, double z, float yaw, float pitch, float roll, float sx, float sy, float sz, boolean foam, int light) {
        if (sx < 0.02F || sy < 0.02F) return;
        BoxModel.Kit k = BoxModel.Kit.of("tide");
        k.rest();
        Beasts.stand(ps, x - cam.x, y - cam.y, z - cam.z, yaw, pitch, roll, 1);
        ps.scale(sx, sy, sz);
        k.draw(foam ? "foam" : "sea", ps, b, light, dark ? foam ? 0xFF59648F : 0xFF1B2136 : -1, false);
        ps.popPose();
    }

    static void world(PoseStack ps, MultiBufferSource b, Vec3 cam, float now) {
        for (Flow f : FLOWS) {
            float t = now - f.start;
            if (t < 0) continue;
            switch (f.kind) {
                case Net.WAVE -> wave(ps, b, cam, f, t);
                case Net.SURGE -> { dark = f.id == 1; surge(ps, b, cam, f, t); dark = false; }
                case Net.JET -> jet(ps, b, cam, f, t);
                case Net.SHELL -> shell(ps, b, cam, f, t);
                default -> tow(ps, b, cam, f, t);
            }
        }
    }

    private static double floor(double x, double z, double near) {
        double y = Minecraft.getInstance().level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Mth.floor(x), Mth.floor(z));
        return Math.abs(y - near) > 4 ? near : y;
    }

    /** Rows of columns, the back ones low, the front one highest and curling over. */
    private static void wave(PoseStack ps, MultiBufferSource b, Vec3 cam, Flow f, float t) {
        Vec3 d = Vec3.directionFromRotation(0, f.yaw), s = new Vec3(-d.z, 0, d.x);
        double front = Tides.reach(t), tall = Tides.tall(t) * Mth.clamp((f.life - t) / 5, 0, 1);
        if (tall < 0.05) return;
        int half = 5 + (int) (front * 0.09), rows = Settings.low() ? 4 : 6;
        int light = Beasts.light(f.at.add(d.scale(front)).add(0, 2, 0));
        for (int r = 0; r < rows; r++) for (int i = -half; i <= half; i++) {
            double back = front - r * 0.98;
            if (back < -0.5) continue;
            float edge = 1 - (float) Math.pow(Math.abs(i) / (half + 1.0), 3), chop = 0.86F + 0.14F * Mth.sin(i * 1.3F + t * 0.55F + r) + 0.08F * Mth.sin(i * 2.9F - t * 0.8F);
            float shape = r == 0 ? 0.80F : r == 1 ? 1.0F : (float) Math.pow(0.70, r - 1);
            double h = Math.max(0.12, Math.round(tall * shape * edge * chop * 8) / 8.0), x = f.at.x + d.x * back + s.x * i, z = f.at.z + d.z * back + s.z * i, y = floor(x, z, f.at.y);
            int whole = Mth.ceil(h);
            for (int k = 0; k < whole; k++) {                                                    // stacked, so the pixels stay square
                float part = (float) Math.min(1, h - k);
                boolean top = k == whole - 1;
                if (r > 1 && k < whole - 2 && r < rows - 1 && Math.abs(i) < half) continue;                   // nobody sees the inside
                cube(ps, b, cam, x, y + k + part / 2, z, f.yaw, 0, 0, 1, part, 1, false, light);
            }
            if (r < 2) {                                                                         // the crest, thrown forward
                double over = r == 0 ? 0.55 : 0.12;
                float q = 0.42F + 0.22F * Beasts.hash(i * 7 + r);
                cube(ps, b, cam, x + d.x * over, y + h + 0.08, z + d.z * over, f.yaw, 0, 0, 1.02F, q, 1.02F, true, light);
                if (r == 0 && tall > 1.5) cube(ps, b, cam, x + d.x * 1.15, y + h - 0.34 - 0.2 * Beasts.hash(i + 31), z + d.z * 1.15, f.yaw, 0, 0, 0.86F, 0.5F, 0.5F, true, light);
            } else if (r == rows - 1) cube(ps, b, cam, x - d.x * 0.7, y + 0.05, z - d.z * 0.7, f.yaw, 0, 0, 1, 0.10F, 0.35F + 0.75F * Beasts.hash(i * 5 + (int) (t / 4)), true, light);
        }
        for (int i = 0; i < (Settings.low() ? 8 : 22); i++) {                                     // spray
            float a = Mth.frac(t * 0.07F + Beasts.hash(i)), w = (Beasts.hash(i + 40) - 0.5F) * 2 * half, z = 0.16F + 0.22F * Beasts.hash(i + 80);
            Vec3 p = f.at.add(d.scale(front + 0.6 + a * 1.8)).add(s.scale(w)).add(0, tall * 0.9 + 1.5 * a - 3.4 * a * a, 0);
            if (p.y > f.at.y) cube(ps, b, cam, p.x, p.y, p.z, f.yaw + i * 40, a * 200, 0, z, z, z, true, light);
        }
    }

    /** The sea comes out of him on all sides, stands like a wall at the edge, and falls: behind it is the beach. */
    private static void surge(PoseStack ps, MultiBufferSource b, Vec3 cam, Flow f, float t) {
        float out = 1 - (1 - Mth.clamp(t / 17, 0, 1)) * (1 - Mth.clamp(t / 17, 0, 1)), rad = 1.4F + (f.len - 1.6F) * out, tall = 6.2F * Mth.clamp(t / 4, 0, 1) * (1 - Pipeline.ss(16, f.life, t));
        if (tall < 0.08F) return;
        int light = Beasts.light(f.at.add(0, 1, 0));
        for (int r = 0; r < (Settings.low() ? 2 : 3); r++) {
            float at = rad - r * 0.95F;
            if (at < 0.6F) continue;
            int n = Math.max(6, Mth.ceil(Mth.TWO_PI * at / 1.02F));
            for (int i = 0; i < n; i++) {
                float a = i * Mth.TWO_PI / n, h = Math.max(0.12F, Math.round(tall * (r == 0 ? 1 : r == 1 ? 0.62F : 0.3F) * (0.80F + 0.20F * Mth.sin(a * 9 + t * 0.7F) + 0.10F * Mth.sin(a * 23 - t)) * 8) / 8F);
                double x = f.at.x + Mth.cos(a) * at, z = f.at.z + Mth.sin(a) * at;
                float yaw = (float) Math.toDegrees(a) + 90;
                int whole = Mth.ceil(h);
                for (int k = 0; k < whole; k++) {
                    float part = Math.min(1, h - k);
                    if (r > 0 && k < whole - 2) continue;
                    cube(ps, b, cam, x, f.at.y + k + part / 2, z, yaw, 0, 0, 1.03F, part, 1, false, light);
                }
                if (r < 2) cube(ps, b, cam, x + Mth.cos(a) * 0.45, f.at.y + h + 0.1, z + Mth.sin(a) * 0.45, yaw, 0, 0, 1.03F, 0.35F + 0.25F * Beasts.hash(i * 3 + r), 1.05F, true, light);
            }
        }
        for (int i = 0; i < (Settings.low() ? 12 : 36); i++) {
            float a = Beasts.hash(i) * Mth.TWO_PI, u = Mth.frac(t * 0.05F + Beasts.hash(i + 60)), z = 0.16F + 0.24F * Beasts.hash(i + 90), at = rad + 0.4F + u * 1.4F;
            cube(ps, b, cam, f.at.x + Mth.cos(a) * at, f.at.y + tall + 1.8F * u - 4 * u * u, f.at.z + Mth.sin(a) * at, i * 40, u * 200, 0, z, z, z, true, light);
        }
    }

    private static void jet(PoseStack ps, MultiBufferSource b, Vec3 cam, Flow f, float t) {
        var e = Minecraft.getInstance().level.getEntity(f.id);
        if (e == null) return;
        float pt = Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false), yaw = e.getViewYRot(pt), pitch = e.getViewXRot(pt);
        Vec3 d = Vec3.directionFromRotation(pitch, yaw), a = e.getEyePosition(pt).add(0, -0.4, 0).add(d.scale(1.0));
        var hit = Minecraft.getInstance().level.clip(new net.minecraft.world.level.ClipContext(a, a.add(d.scale(f.len)), net.minecraft.world.level.ClipContext.Block.COLLIDER, net.minecraft.world.level.ClipContext.Fluid.NONE, e));
        double far = hit.getLocation().distanceTo(a), to = Math.min(far, t * 4.5), from = Math.max(0, (t - f.life + 4) * 4.5);
        int light = Beasts.light(a);
        Vec3 out = new Vec3(-d.z, 0, d.x).normalize(), over = out.cross(d);
        for (double x = from; x < to; x += 0.62) {
            float open = Math.min(1, 0.45F + (float) x * 0.25F), w = (0.56F + 0.12F * Mth.sin((float) x * 2.1F - t * 2.4F)) * open;
            Vec3 p = a.add(d.scale(x));
            cube(ps, b, cam, p.x, p.y, p.z, yaw, pitch, (float) x * 24 - t * 30, w, w, 0.66F, false, light);
            for (int j = 0; j < (Settings.low() ? 1 : 2); j++) {                                  // white water wound round it
                double g = x * 1.25 - t * 0.9 + j * Math.PI, r = 0.46 * open, z = 0.17 + 0.10 * Beasts.hash((int) (x * 5) + j * 31);
                Vec3 q = p.add(out.scale(Math.cos(g) * r)).add(over.scale(Math.sin(g) * r));
                cube(ps, b, cam, q.x, q.y, q.z, yaw, pitch, (float) Math.toDegrees(g), (float) z, (float) z, 0.6F, true, light);
            }
        }
        for (int i = 0; i < (Settings.low() ? 5 : 14); i++) {                                     // what falls off it on the way
            float u = Mth.frac(t * 0.11F + Beasts.hash(i + 11)), z = 0.15F * (1 - u);
            double x = from + (to - from) * Beasts.hash(i + 70);
            Vec3 p = a.add(d.scale(x)).add(out.scale((Beasts.hash(i) - 0.5) * 1.3)).add(0, 0.25 * u - 1.6 * u * u, 0);
            if (to > from + 1) cube(ps, b, cam, p.x, p.y, p.z, i * 40, u * 200, 0, z, z, z, i % 2 == 0, light);
        }
        for (int i = 0; i < 16; i++) {
            float r = Mth.frac(t * 0.21F + i * 0.37F), g = i * 2.4F, z = 0.42F * (1 - r) + 0.06F;
            Vec3 side = new Vec3(-d.z, 0, d.x).normalize(), up = side.cross(d), p = a.add(d.scale(to - r * 1.2)).add(side.scale(Mth.cos(g) * r * 1.7)).add(up.scale(Mth.sin(g) * r * 1.7));
            if (to > from) cube(ps, b, cam, p.x, p.y, p.z, yaw + i * 33, pitch, i * 50, z, z, z, true, light);
        }
    }

    /** Cubes going round him in four belts, the lowest widest. */
    private static void shell(PoseStack ps, MultiBufferSource b, Vec3 cam, Flow f, float t) {
        var e = Minecraft.getInstance().level.getEntity(f.id);
        var mc = Minecraft.getInstance();
        if (e == null) return;
        boolean me = e == mc.player && mc.options.getCameraType().isFirstPerson();
        Vec3 c = e.getPosition(mc.getTimer().getGameTimeDeltaPartialTick(false));
        float up = Pipeline.ss(0, 7, t), out = Pipeline.ss(f.life - 7, f.life, t);
        int light = Beasts.light(c.add(0, 1, 0));
        for (int r = 0; r < (me ? 2 : 5); r++) {
            float rad = new float[]{1.45F, 1.55F, 1.45F, 1.15F, 0.62F}[r] * (1 + out * 0.7F), y = 0.25F + r * 0.52F, sz = 0.58F * (1 - out);
            if (y > up * 2.7F) continue;
            int n = r == 4 ? 5 : r == 3 ? 9 : 12;
            for (int i = 0; i < n; i++) {
                float a = i * Mth.TWO_PI / n + (r % 2 == 0 ? 1 : -1) * t * 0.085F, w = sz * (0.82F + 0.25F * Mth.sin(t * 0.4F + i * 1.7F + r));
                cube(ps, b, cam, c.x + Mth.cos(a) * rad, c.y + y + 0.06 * Mth.sin(t * 0.3F + i), c.z + Mth.sin(a) * rad, (float) Math.toDegrees(a), 0, 0, w * 0.45F, w, w * 1.1F, (i * 5 + r * 3) % 13 == 0, light);
            }
        }
    }

    /** A sheet of it over the ground, running the wrong way, and then a lump that closes. */
    private static void tow(PoseStack ps, MultiBufferSource b, Vec3 cam, Flow f, float t) {
        Vec3 d = Vec3.directionFromRotation(0, f.yaw), s = new Vec3(-d.z, 0, d.x);
        float grow = Pipeline.ss(0, 5, t), shut = Pipeline.ss(12, 20, t), gone = Pipeline.ss(20, f.life, t);
        int light = Beasts.light(f.at.add(d.scale(3)).add(0, 1, 0));
        for (int r = 0; r < 13; r++) {
            float run = Mth.frac(r / 13F - t * 0.075F) * 12.5F + 1.2F;
            if (run > 1.6F + 12.5F * grow * (1 - shut * 0.9F)) continue;
            int half = 1 + (int) (run * 0.36F);
            for (int i = -half; i <= half; i++) {
                double x = f.at.x + d.x * run + s.x * i, z = f.at.z + d.z * run + s.z * i, y = floor(x, z, f.at.y);
                float h = (0.22F + 0.26F * Mth.sin(run * 1.1F + i * 0.8F) * Mth.sin(run * 0.5F) + 0.28F * (1 - run / 14)) * (1 - gone);
                cube(ps, b, cam, x, y + h / 2, z, f.yaw, 0, 0, 1, Math.max(0.1F, h), 1, Math.floorMod(r * 5 + i * 3, 13) == 0, light);
            }
        }
        float lump = Pipeline.ss(10, 19, t) * (1 - gone);
        if (lump > 0.03F) for (int i = 0; i < 16; i++) {
            float a = i * 2.4F + t * 0.4F, y = (i % 4) * 0.55F, w = (1.35F - Math.abs(y - 0.8F) * 0.5F) * (1.7F - 0.7F * lump);
            Vec3 p = f.at.add(d.scale(1.9)).add(Mth.cos(a) * w, 0.35 + y, Mth.sin(a) * w);
            cube(ps, b, cam, p.x, p.y, p.z, (float) Math.toDegrees(a), 0, 0, 0.8F * lump, 0.7F * lump, 0.8F * lump, i % 5 == 0, light);
        }
    }
}
