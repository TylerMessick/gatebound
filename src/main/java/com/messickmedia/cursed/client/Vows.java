package com.messickmedia.cursed.client;

import java.util.ArrayList;
import java.util.List;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.Vec3;

import com.messickmedia.cursed.Net;
import com.messickmedia.cursed.Vow;

/** What Yuta's side of things looks like: her arm, her teeth, her hands round him, words, broken sky, light, and swords. */
final class Vows {
    private Vows() {}

    record Act(int start, int kind, Vec3 at, float a, float b, float c, int life, int id) {}

    private static final List<Act> ACTS = new ArrayList<>();

    static boolean none() { return ACTS.isEmpty(); }
    static void cue(Net.Cue q, Vec3 at, int now) { ACTS.add(new Act(now, q.id(), at, q.a(), q.b(), q.c(), q.n(), q.color())); }
    static void tick(int now) { ACTS.removeIf(a -> now - a.start > a.life); }
    static void clear() { ACTS.clear(); }

    static float ss(float a, float b, float x) { return Pipeline.ss(a, b, x); }
    static float h(int i) { return Beasts.hash(i); }
    static float pt() { return Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false); }
    static Entity who(int id) { return id == 0 ? null : Minecraft.getInstance().level.getEntity(id); }
    static float yaw(Vec3 d) { return (float) Math.toDegrees(Math.atan2(-d.x, d.z)); }
    static float pitch(Vec3 d) { return (float) -Math.toDegrees(Math.atan2(d.y, d.horizontalDistance())); }

    /** One piece of a kit, anywhere, any way round. */
    static void piece(PoseStack ps, MultiBufferSource b, Vec3 cam, BoxModel.Kit k, String part, Vec3 p, float yaw, float pitch, float roll, float sx, float sy, float sz, int light, int color, boolean lit) {
        Beasts.stand(ps, p.x - cam.x, p.y - cam.y, p.z - cam.z, yaw, pitch, roll, 1);
        ps.scale(sx, sy, sz);
        if (part.equals("pink") || part.equals("gold")) k.shine(part, ps, b, -1);
        else k.draw(part, ps, b, light, color, lit);
        ps.popPose();
    }

    static void world(PoseStack ps, MultiBufferSource.BufferSource b, Vec3 cam, float now) {
        for (Act a : ACTS) {
            float t = now - a.start;
            if (t < 0 || a.at.distanceToSqr(cam) > 72 * 72) continue;
            switch (a.kind) {
                case Vow.B_HAND -> hand(ps, b, cam, a, t);
                case Vow.B_MAW -> maw(ps, b, cam, a, t);
                case Vow.B_SHELTER -> shelter(ps, b, cam, a, t);
                case Vow.B_WORD -> word(ps, b, cam, a, t);
                case Vow.B_ICE -> ice(ps, b, cam, a, t);
                case Vow.B_BEAM -> love(ps, b, cam, a, t);
                case Vow.B_LADDER -> ladder(ps, b, cam, a, t);
                case Vow.B_SWORD -> sword(ps, b, cam, a, t);
                case Vow.B_FIELD -> field(ps, b, cam, a, t);
                case Vow.B_TRAIL -> trail(ps, b, cam, a, t);
                case Vow.B_FOLD -> fold(ps, b, cam, a, t);
                case Vow.B_FUSE -> fuse(ps, b, cam, a, t);
                default -> mend(ps, b, cam, a, t);
            }
        }
        if (!ACTS.isEmpty()) {
            BoxModel.Kit.of("vow").flush(b);
            BoxModel.Kit.of("rika").flush(b);
            BoxModel.Kit.of("light").flush(b);
        }
    }

    private static void curl(BoxModel.Kit k, float much, float thumb) {
        for (int i = 0; i < 4; i++) {
            float m = much * (1 + 0.10F * i);
            BoxModel.turn(k.p.get("f" + i), m * 0.8F, 0, 0);
            BoxModel.turn(k.p.get("g" + i), m, 0, 0);
            BoxModel.turn(k.p.get("h" + i), m * 0.7F, 0, 0);
        }
        BoxModel.turn(k.p.get("th"), thumb * 0.5F, thumb * 0.6F, 0);
        BoxModel.turn(k.p.get("ti"), 0, thumb * 0.6F, 0);
    }

    static void hole(PoseStack ps, MultiBufferSource b, Vec3 cam, Vec3 at, float yaw, float pitch, float size, float t, float life) {
        float k = (1 - (1 - Mth.clamp(t / 5, 0, 1)) * (1 - Mth.clamp(t / 5, 0, 1))) * Mth.clamp((life - t) / 5, 0, 1);
        if (k < 0.03F) return;
        BoxModel.Kit s = BoxModel.Kit.of("shade");
        s.rest();
        piece(ps, b, cam, s, "pool", at, yaw, pitch, Math.round(t * 0.9F) * 11.25F, size / 1.7F * k, size / 1.7F * k, size / 1.7F * k, Beasts.light(at), -1, false);
    }

    // ---------------------------------------------------------------- her arm
    private static Vec3 bow(Vec3 a, Vec3 m, Vec3 z, float u) { return a.scale((1 - u) * (1 - u)).add(m.scale(2 * u * (1 - u))).add(z.scale(u * u)); }

    private static void hand(PoseStack ps, MultiBufferSource b, Vec3 cam, Act a, float t) {
        Vec3 f = Vec3.directionFromRotation(0, a.a);
        Entity e = who(a.id);
        Vec3 to = e != null ? e.getPosition(pt()).add(0, e.getBbHeight() * 0.55, 0) : a.at.add(f.scale(a.b)).add(0, a.c + (t < Vow.GRAB || t > Vow.SLAM ? 0 : 3.2 * Mth.sin((t - Vow.GRAB) / (Vow.SLAM - Vow.GRAB) * Mth.PI)), 0);
        float out = ss(3, Vow.GRAB, t) * (1 - ss(32, a.life - 2, t)), shut = ss(Vow.GRAB - 3, Vow.GRAB + 1, t) * (1 - ss(Vow.SLAM + 1, Vow.SLAM + 6, t));
        hole(ps, b, cam, a.at, a.a, 0, 3.6F, t, a.life);
        if (out < 0.03F) return;
        Vec3 tip = a.at.lerp(to.add(0, 0.75, 0).subtract(f.scale(0.35)), out), mid = a.at.lerp(tip, 0.5).add(0, 1.2 + 0.9 * out, 0);
        BoxModel.Kit k = BoxModel.Kit.of("vow");
        double len = a.at.distanceTo(tip) * 1.08;
        int n = Math.max(1, Mth.ceil(len / 1.15)), light = Beasts.light(tip);
        for (int i = 0; i < n; i++) {
            float u = (i + 0.35F) / n;
            Vec3 p = bow(a.at, mid, tip, u), d = bow(a.at, mid, tip, Math.min(1, u + 0.05F)).subtract(bow(a.at, mid, tip, Math.max(0, u - 0.05F)));
            k.rest();
            float z = 1.02F + 0.28F * u;
            piece(ps, b, cam, k, "seg", p, yaw(d), pitch(d), i * 7, z, z, (float) (len / n) * 1.08F, light, -1, false);
        }
        Vec3 d = tip.subtract(bow(a.at, mid, tip, 0.86F));
        k.rest();
        curl(k, -14 + 60 * shut, 10 + 40 * shut);
        piece(ps, b, cam, k, "hand", tip, yaw(d), pitch(d) * (1 - 0.6F * shut), 0, 1.55F, 1.55F, 1.55F, light, -1, false);
    }

    // ---------------------------------------------------------------- her teeth
    private static void maw(PoseStack ps, MultiBufferSource b, Vec3 cam, Act a, float t) {
        Vec3 f = Vec3.directionFromRotation(0, a.a), out = a.at.subtract(f.scale(1.6)).add(0, -3.2, 0), in = a.at.add(f.scale(Math.max(0.2, a.b - 2.3))).add(0, a.c - 0.5, 0);
        float go = ss(1, 11, t), back = ss(21, a.life - 1, t), bite = ss(Vow.BITE - 2, Vow.BITE, t), open = ss(4, 10, t) * (1 - bite);
        Vec3 p = out.lerp(in, go * (1 - back)).add(0, 1.9 * Mth.sin(go * Mth.PI) * (1 - back), 0);
        hole(ps, b, cam, a.at.subtract(f.scale(1.6)).add(0, 0.05, 0), 0, -90, 5.4F, t, a.life);
        BoxModel.Kit k = BoxModel.Kit.of("rika");
        k.rest();
        BoxModel.turn(k.p.get("body"), 30 * go + 14 * bite * (1 - back), 0, 0);
        BoxModel.turn(k.p.get("head"), -34 * open - 8 * go + 16 * bite * (1 - back), 0, Mth.sin(t * 1.9F) * 5 * bite * (1 - ss(18, 21, t)));
        BoxModel.turn(k.p.get("jaw"), 58 * open + 3, 0, 0);
        for (int i = -1; i <= 1; i += 2) {
            String s = i < 0 ? "R" : "L";
            BoxModel.turn(k.p.get("arm" + s), -72 * go - 24 * bite, 0, i * (-34 * open + 14 * bite));
            BoxModel.turn(k.p.get("fore" + s), -30 * open - 40 * bite, 0, 0);
            BoxModel.turn(k.p.get("hand" + s), 26 * open, 0, 0);
        }
        Beasts.stand(ps, p.x - cam.x, p.y - cam.y, p.z - cam.z, a.a, 0, 0, 1.25F);
        ps.translate(0, -1.5, 0);
        k.draw("body", ps, b, Beasts.light(a.at.add(0, 1.5, 0)), -1, true);
        ps.popPose();
    }

    private static void shelter(PoseStack ps, MultiBufferSource b, Vec3 cam, Act a, float t) {
        Entity e = who(a.id);
        var mc = Minecraft.getInstance();
        if (e == null) return;
        boolean me = e == mc.player && mc.options.getCameraType().isFirstPerson();
        float in = ss(0, 6, t) * (1 - ss(a.life - 7, a.life, t)), y = e.getViewYRot(pt()), breath = Mth.sin(t * 0.13F);
        if (in < 0.03F) return;
        Vec3 c = e.getPosition(pt()), f = Vec3.directionFromRotation(0, y), s = new Vec3(-f.z, 0, f.x);
        BoxModel.Kit k = BoxModel.Kit.of("vow");
        int light = Beasts.light(c.add(0, 1, 0));
        for (int i = -1; i <= 1; i += 2) {
            Vec3 p = c.add(s.scale(i * (2.6 - 1.25 * in))).add(f.scale(-0.25)).add(0, me ? 0.15 : 1.05 + 0.05 * breath, 0);
            k.rest();
            curl(k, 8 + 22 * in + 2 * breath, 20 * in);
            float z = (me ? 1.1F : 1.75F) * (0.4F + 0.6F * in);
            piece(ps, b, cam, k, "hand", p, y - i * 30 * in, -16, i * 82, z, z, z, light, -1, false);
            if (me) continue;
            Vec3 d = f.scale(-1).add(s.scale(i * 0.55)).normalize();
            for (int j = 0; j < 2; j++) piece(ps, b, cam, k, "seg", p.add(d.scale(1.35 + j * 1.2)).add(0, 0.35 + 0.42 * j, 0), y + 180 - i * 30, 18, i * 40, 1.25F * in, 1.25F * in, 1.25F, light, -1, false);
        }
    }

    // ---------------------------------------------------------------- what he says
    private static final int[] SAID = {-1, 0xFF9A6CFF, 0xFFE2CCFF};

    private static void word(PoseStack ps, MultiBufferSource b, Vec3 cam, Act a, float t) {
        Vec3 d = Vec3.directionFromRotation(a.b, a.a), up = Vec3.directionFromRotation(a.b - 90, a.a), s = d.cross(up);
        BoxModel.Kit k = BoxModel.Kit.of("light");
        k.rest();
        int color = SAID[Mth.clamp(a.id, 0, 2)];
        for (int i = 0; i < 6; i++) {
            float q = t - i * 1.25F, u = q / 9;
            if (u < 0 || u > 1) continue;
            float r = 0.30F + 2.7F * u, w = 0.30F * (1 - u) * (0.35F + 0.65F * u) + 0.03F, spin = i % 2 == 0 ? 0 : 45;
            Vec3 c = a.at.add(d.scale(a.c * u)), x = s.scale(Mth.cos(spin * Mth.DEG_TO_RAD)).add(up.scale(Mth.sin(spin * Mth.DEG_TO_RAD))), y = up.scale(Mth.cos(spin * Mth.DEG_TO_RAD)).subtract(s.scale(Mth.sin(spin * Mth.DEG_TO_RAD)));
            for (int j = 0; j < 4; j++) {                                                           // squares, not rings: this is still Minecraft
                Vec3 o = (j % 2 == 0 ? y : x).scale(j < 2 ? r : -r);
                float along = 2 * r * 0.72F;
                light(ps, b, cam, k, "pink", c.add(o), a.a, a.b, spin, j % 2 == 0 ? along : w, j % 2 == 0 ? w : along, w * 1.6F, -1);
                light(ps, b, cam, k, "core", c.add(o), a.a, a.b, spin, j % 2 == 0 ? along * 0.8F : w * 0.4F, j % 2 == 0 ? w * 0.4F : along * 0.8F, w * 0.5F, color);
                Vec3 e = x.scale(j % 2 == 0 ? r : -r).add(y.scale(j < 2 ? r : -r)).scale(0.86);        // and a tooth at every corner
                light(ps, b, cam, k, "core", c.add(e), a.a, a.b, spin + 45, w * 0.9F, w * 0.9F, w * 2.4F, color);
            }
        }
    }

    /** Light of any part, tinted. */
    private static void light(PoseStack ps, MultiBufferSource b, Vec3 cam, BoxModel.Kit k, String part, Vec3 p, float yaw, float pitch, float roll, float sx, float sy, float sz, int color) {
        Beasts.stand(ps, p.x - cam.x, p.y - cam.y, p.z - cam.z, yaw, pitch, roll, 1);
        ps.scale(sx, sy, sz);
        k.shine(part, ps, b, color);
        ps.popPose();
    }

    /** Where somebody has just been: the air, in threads, catching up with him. */
    private static void trail(PoseStack ps, MultiBufferSource b, Vec3 cam, Act a, float t) {
        Vec3 d = Vec3.directionFromRotation(a.b, a.a), up = Vec3.directionFromRotation(a.b - 90, a.a), s = d.cross(up);
        BoxModel.Kit k = BoxModel.Kit.of("light");
        k.rest();
        float gone = 1 - ss(3, a.life, t);
        for (int i = 0; i < (Settings.low() ? 9 : 22); i++) {
            float w = i * 2.4F, r = 0.25F + 0.75F * h(i), lag = 0.25F * h(i + 7), head = a.c * ss(0, 5, t + 1), tail = a.c * ss(1 + 5 * lag, 9 + 6 * lag, t), len = head - tail, z = (0.02F + 0.035F * h(i + 3)) * gone;
            if (len < 0.1F || z < 0.004F) continue;
            len *= 0.45F + 0.5F * h(i + 5);
            light(ps, b, cam, k, "core", a.at.add(d.scale(tail + (head - tail) * h(i + 9) * 0.5 + len / 2)).add(s.scale(Mth.cos(w) * r * 0.7)).add(up.scale(Mth.sin(w) * r)), a.a, a.b, 0, z, z, len, 0xFFB9C4D4);
        }
    }

    /** While he speaks the chant: lines closing on his hand from everywhere, thinner and faster, and the line it will be. */
    private static void fold(PoseStack ps, MultiBufferSource b, Vec3 cam, Act a, float t) {
        Entity e = who(a.id);
        if (e == null || !Poses.TRACKS.containsKey(a.id)) return;                                   // stopped: so does this
        float g = ss(2, 58, t), y = e.getViewYRot(pt());
        Vec3 f = Vec3.directionFromRotation(0, y), s = new Vec3(-f.z, 0, f.x), c = e.getPosition(pt()).add(0, 1.25, 0).add(f.scale(0.75));
        BoxModel.Kit k = BoxModel.Kit.of("light");
        k.rest();
        for (int i = 0; i < (Settings.low() ? 12 : 30); i++) {
            float q = t * (0.035F + 0.02F * h(i)) + h(i + 50), u = Mth.frac(q);
            int n = i + 30 * (int) q;
            Vec3 d = Vec3.directionFromRotation(h(n + 1) * 100 - 72, h(n + 2) * 360);
            float r = 4.4F * (1 - u) * (1 - u) + 0.15F, len = 1.7F * (1 - u) * Math.min(1, u * 5) * (0.4F + 0.6F * g), z = 0.028F + 0.03F * g;
            Vec3 p = c.add(d.scale(r + len / 2));
            z *= ss(1.6F, 4.2F, (float) p.distanceTo(cam)) * 0.75F;                                // none in the face of whoever looks
            if (len > 0.05F && z > 0.004F) light(ps, b, cam, k, "core", p, yaw(d), pitch(d), 0, z, z, len, i % 3 == 0 ? 0xFFFF2A20 : 0xFFD8D8DC);
        }
        float wide = 0.6F + 11 * g * g, beat = 1 + 0.25F * Mth.sin(t * 1.1F);
        light(ps, b, cam, k, "core", c.add(f.scale(0.4)), y, 0, -5.7F, wide, 0.022F * beat, 0.022F, 0xFFFF2018);
        for (int i = -1; i <= 1; i += 2) light(ps, b, cam, k, "core", c.add(f.scale(0.4)).add(s.scale(i * 0.02)).add(0, i * 0.07 * g, 0), y, 0, -5.7F, wide * 0.7F, 0.012F, 0.012F, 0xFFF4F0F0);
    }

    /** Two souls into one: everything between his hands runs together. */
    private static void fuse(PoseStack ps, MultiBufferSource b, Vec3 cam, Act a, float t) {
        Entity e = who(a.id);
        if (e == null || t > 12.5F) return;
        Vec3 f = Vec3.directionFromRotation(0, e.getViewYRot(pt()));
        gather(ps, b, cam, e.getPosition(pt()).add(0, 1.3, 0).add(f.scale(0.9)), t, 10, 0.75F, "core", "pink");
    }

    /** The place in front of his fist, in pieces. */
    private static void ice(PoseStack ps, MultiBufferSource b, Vec3 cam, Act a, float t) {
        Vec3 d = Vec3.directionFromRotation(a.b, a.a), up = Vec3.directionFromRotation(a.b - 90, a.a), s = d.cross(up);
        BoxModel.Kit k = BoxModel.Kit.of("light");
        k.rest();
        float fly = Math.max(0, t - 3), gone = 1 - ss(12, a.life, t);
        int n = Settings.low() ? 16 : 34;
        for (int i = 0; i < n; i++) {
            float w = i * 2.4F, r = 0.22F + 0.40F * Mth.sqrt(i), z = (0.34F + 0.42F * h(a.id + i)) * gone * Math.min(1, t / 1.5F);
            Vec3 o = up.scale(Mth.sin(w)).add(s.scale(Mth.cos(w))), p = a.at.add(o.scale(r + fly * (0.05 + 0.08 * h(i + 3)))).add(d.scale(fly * (0.32 + 0.30 * h(i + 9)))).add(0, -0.018 * fly * fly, 0);
            piece(ps, b, cam, k, "ice", p, a.a + fly * 26 * (h(i + 5) - 0.5F), a.b + fly * 30 * (h(i + 6) - 0.5F), w * 57 + fly * 14 * (h(i + 7) - 0.5F), z, z * (0.6F + 0.7F * h(i + 8)), 0.6F, 15728880, -1, true);
        }
    }

    // ---------------------------------------------------------------- light
    /** A beam from a to where it ends: bright inside, colored outside, in blocks that turn. */
    static void beam(PoseStack ps, MultiBufferSource b, Vec3 cam, Vec3 a, Vec3 d, double far, float wide, float t, String skin) {
        BoxModel.Kit k = BoxModel.Kit.of("light");
        k.rest();
        float yaw = yaw(d), pitch = pitch(d);
        float lead = Math.min(2.4F, (float) far), beat = 1 + 0.05F * Mth.sin(t * 2.3F);
        for (int i = 0; i < 5; i++) {                                                               // narrow where it leaves him
            float w = wide * beat * (0.30F + 0.14F * i), x = lead * (i + 0.5F) / 5;
            piece(ps, b, cam, k, "core", a.add(d.scale(x)), yaw, pitch, 45, w * 0.32F, w * 0.32F, lead / 5, 15728880, -1, false);
            piece(ps, b, cam, k, skin, a.add(d.scale(x)), yaw, pitch, 45, w * 0.8F, w * 0.8F, lead / 5, 15728880, -1, true);
        }
        float body = (float) far - lead;
        if (body > 0.05F) {
            Vec3 m = a.add(d.scale(lead + body / 2));
            float w = wide * beat;
            piece(ps, b, cam, k, "core", m, yaw, pitch, 45, w * 0.32F, w * 0.32F, body, 15728880, -1, false);
            for (int i = 0; i < 4; i++) light(ps, b, cam, k, skin, m, yaw, pitch, 45 + i * 22.5F, w * (0.46F + 0.20F * i), w * (0.46F + 0.20F * i), body, dim(0.95F - 0.24F * i));       // fainter outwards
        }
        int n = Math.max(1, Mth.ceil(far / (Settings.low() ? 3.2 : 1.1)));
        float step = (float) far / n;
        for (int i = 0; i < n; i++) {                                                               // splinters of it, running along
            float g = i * 2.4F + t * 0.5F, w = wide * (0.52F + 0.16F * h(i + 8));
            Vec3 o = Vec3.directionFromRotation(pitch - 90, yaw).scale(Mth.sin(g) * w).add(new Vec3(-d.z, 0, d.x).scale(Mth.cos(g) * w));
            piece(ps, b, cam, k, "core", a.add(d.scale(Mth.frac(t * 0.13F + h(i)) * far)).add(o), yaw, pitch, 0, 0.05F, 0.05F, 0.7F + 0.9F * h(i + 3), 15728880, -1, false);
        }
        Vec3 end = a.add(d.scale(far));
        for (int i = 0; i < (Settings.low() ? 5 : 12); i++) {
            float u = Mth.frac(t * 0.17F + h(i)), w = i * 2.4F, z = wide * 0.45F * (1 - u);
            piece(ps, b, cam, k, i % 3 == 0 ? "core" : skin, end.add(Mth.cos(w) * u * wide * 1.7, (h(i + 5) - 0.3) * u * wide * 2, Mth.sin(w) * u * wide * 1.7), i * 40, t * 14, 0, z, z, z, 15728880, -1, true);
        }
    }

    static double reach(Entity e, Vec3 a, Vec3 d, double far) { return Minecraft.getInstance().level.clip(new ClipContext(a, a.add(d.scale(far)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, e)).getLocation().distanceTo(a); }

    /** Something drawn together out of the air into one point. */
    static void gather(PoseStack ps, MultiBufferSource b, Vec3 cam, Vec3 c, float t, float over, float size, String core, String skin) {
        BoxModel.Kit k = BoxModel.Kit.of("light");
        k.rest();
        float g = ss(2, over, t), z = size * (0.25F + 0.75F * g) * (1 + 0.07F * Mth.sin(t * 2.1F));
        piece(ps, b, cam, k, core, c, t * 9, t * 6, 0, z * 0.42F, z * 0.42F, z * 0.42F, 15728880, -1, false);
        for (int i = 0; i < 3; i++) piece(ps, b, cam, k, skin, c, -t * 7 + i * 30, t * 11 + i * 20, 20, z * (0.65F + 0.3F * i), z * (0.65F + 0.3F * i), z * (0.65F + 0.3F * i), 15728880, -1, true);
        int n = Settings.low() ? 12 : 30;
        for (int i = 0; i < n; i++) {
            float u = Mth.frac(i * 0.618F + t * 0.075F), w = i * 2.4F + u * 2, r = 3.0F * (1 - u) * (1 - u), q = 0.10F * Mth.sin(u * Mth.PI) * g;
            if (q > 0.01F) piece(ps, b, cam, k, i % 3 == 0 ? core : skin, c.add(Mth.cos(w) * r, (h(i) - 0.5) * 2.4 * (1 - u), Mth.sin(w) * r), i * 40, t * 10, 0, q, q, q, 15728880, -1, true);
        }
    }

    private static void love(PoseStack ps, MultiBufferSource b, Vec3 cam, Act a, float t) {
        Entity e = who(a.id);
        if (e == null) return;
        Vec3 d = e.getViewVector(pt()), o = e.getEyePosition(pt()).add(0, -0.35, 0).add(d.scale(1.15));
        if (t < Vow.CHARGE) {
            gather(ps, b, cam, o, t, Vow.CHARGE, 0.85F, "core", "pink");
            return;
        }
        float q = t - Vow.CHARGE, wide = 2.7F * ss(0, 2.5F, q) * (1 - ss(23, a.life - Vow.CHARGE, q));
        if (wide > 0.05F) beam(ps, b, cam, o, d, Math.min(q * 9, reach(e, o, d, Vow.BEAM_FAR)), wide, t, "pink");
    }

    private static void ladder(PoseStack ps, MultiBufferSource b, Vec3 cam, Act a, float t) {
        BoxModel.Kit k = BoxModel.Kit.of("light");
        k.rest();
        float hit = ss(8, 10.5F, t), gone = 1 - ss(20, a.life, t), w = (0.08F + 1.05F * hit) * gone, high = 22;
        if (w < 0.02F) return;
        for (int i = 0; i < 8; i++) {
            double y = (i + 0.5) * high / 8;
            piece(ps, b, cam, k, "core", a.at.add(0, y, 0), 0, 0, 0, w * 0.6F, high / 8F, w * 0.6F, 15728880, 0xFFFFF6DC, false);
            piece(ps, b, cam, k, "gold", a.at.add(0, y, 0), 45 + t * 3, 0, 0, w * 1.15F, high / 8F * 0.9F, w * 1.15F, 15728880, -1, true);
        }
        for (int i = 0; i < 6; i++) {                                                               // the rungs come down it
            float u = Mth.frac(i / 6F + t * 0.035F);
            double y = 12 * (1 - u);
            float r = (0.8F + 0.5F * hit) * gone;
            for (int j = 0; j < 4; j++) {
                float yaw = j * 90 + 20 * i;
                piece(ps, b, cam, k, "core", a.at.add(Vec3.directionFromRotation(0, yaw).scale(r)).add(0, y, 0), yaw, 0, 0, 2 * r, 0.07F, 0.07F, 15728880, 0xFFFFE08A, false);
            }
        }
    }

    // ---------------------------------------------------------------- swords
    private static void sword(PoseStack ps, MultiBufferSource b, Vec3 cam, Act a, float t) {
        Entity e = who(a.id);
        Vec3 to = e != null ? e.getBoundingBox().getCenter() : a.at.add(Vec3.directionFromRotation(0, a.a).scale(a.b)).add(0, a.c, 0), up = a.at.add(0, 1.9, 0), d = to.subtract(up);
        float fly = ss(3, 7, t);
        Vec3 p = a.at.lerp(up, ss(0, 3, t)).lerp(to.subtract(d.normalize().scale(0.9)), fly * fly);
        BoxModel.Kit k = BoxModel.Kit.of("vow");
        k.rest();
        float z = 1.35F * (1 - ss(12, a.life, t)), turn = 1 - ss(0, 3, t);
        if (z > 0.03F) piece(ps, b, cam, k, "sword", p, yaw(d), Mth.lerp(turn, pitch(d), 88), t * 20 * (1 - fly), z, z, z, Beasts.light(p), -1, false);
    }

    /** One for every technique, over and over, as far as one can see. */
    private static void field(PoseStack ps, MultiBufferSource b, Vec3 cam, Act a, float t) {
        BoxModel.Kit k = BoxModel.Kit.of("vow");
        k.rest();
        int n = Settings.low() ? 40 : 86, light = Beasts.light(a.at.add(0, 1, 0));
        for (int i = 0; i < n; i++) {
            float w = i * 2.39996F, r = 2.4F + (a.b - 3.4F) * Mth.sqrt((i + 0.5F) / n), up = ss(r * 0.7F, r * 0.7F + 5, t) * (1 - ss(a.life - 12, a.life, t));
            if (up < 0.02F) continue;
            double x = a.at.x + Mth.cos(w) * r, z = a.at.z + Mth.sin(w) * r;
            if (Math.hypot(x - cam.x, z - cam.z) < 1.6) continue;
            float over = up < 1 && t < 40 ? 0.25F * Mth.sin(up * Mth.PI) : 0;
            piece(ps, b, cam, k, "grave", new Vec3(x, a.at.y - 1.6 * (1 - up) + over, z), h(i) * 360, (h(i + 40) - 0.5F) * 34, (h(i + 80) - 0.5F) * 30, 1.25F, 1.25F, 1.25F, light, -1, false);
        }
    }

    private static void mend(PoseStack ps, MultiBufferSource b, Vec3 cam, Act a, float t) {
        Entity e = who(a.id);
        Vec3 c = e != null ? e.getPosition(pt()) : a.at;
        BoxModel.Kit k = BoxModel.Kit.of("light");
        k.rest();
        float on = ss(4, 10, t) * (1 - ss(a.life - 8, a.life, t));
        for (int i = 0; i < (Settings.low() ? 20 : 48); i++) {                                     // threads of light going up round him, not snow
            float u = Mth.frac(i * 0.137F + t * 0.028F), r = i % 3 == 0 ? 0.55F : 0.8F + (a.b - 1) * h(i), w = i * 2.4F + t * 0.05F, z = 0.035F * Mth.sin(u * Mth.PI) * on;
            Vec3 p = c.add(Mth.cos(w) * r, 0.1 + u * 2.6, Mth.sin(w) * r);
            if (z < 0.006F || p.distanceToSqr(cam) < 4) continue;
            light(ps, b, cam, k, "core", p, i * 40, 0, 0, z, 0.35F + 0.5F * h(i + 4), z, i % 2 == 0 ? -1 : 0xFFB07CFF);
            if (i % 3 == 0) light(ps, b, cam, k, "pink", p, i * 40, 0, 0, z * 4, 0.45F + 0.4F * h(i + 4), z * 4, -1);
        }
    }

    private static int dim(float k) { int c = (int) (255 * Mth.clamp(k, 0, 1)); return 0xFF000000 | c << 16 | c << 8 | c; }
}
