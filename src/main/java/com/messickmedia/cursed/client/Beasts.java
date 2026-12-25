package com.messickmedia.cursed.client;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

import com.messickmedia.cursed.Manipulation;
import com.messickmedia.cursed.Net;

/** Boxes and pixels that belong to no mob: what grows on him, what he throws, and the long things that crawl out of the air. */
final class Beasts {
    private Beasts() {}

    private record Serpent(int start, Vec3 at, float yaw, float b, float len, int kind, int life) {}
    private record Fly(int start, Vec3 at, Vec3 to, int target, int life, int seed) {}
    private record Gate(int start, Vec3 at, float yaw, float pitch, float size, int life, int sort) {}
    private record Relic(int start, Vec3 at, int life) {}
    private record Eat(int start, Vec3 from, boolean quick, int life) {}

    private static final List<Serpent> SERPENTS = new ArrayList<>();
    private static final List<Fly> FLIES = new ArrayList<>();
    private static final List<Gate> GATES = new ArrayList<>();
    private static final Map<Integer, Relic> RELICS = new HashMap<>();
    private static final Map<Integer, List<Eat>> EATS = new HashMap<>();
    private static final Map<Integer, Integer> VORTEX = new HashMap<>();

    static void cue(Net.Cue q, Vec3 at, int now) {
        switch (q.kind()) {
            case Net.GATE -> GATES.add(new Gate(now, at, q.a(), q.b(), q.c(), q.n(), q.id()));
            case Net.SWARM -> FLIES.add(new Fly(now, at, at.add(q.a(), q.b(), q.c()), q.id(), q.n(), q.color()));
            case Net.SERPENT -> SERPENTS.add(new Serpent(now, at, q.a(), q.b(), q.c(), q.id(), q.n()));
            case Net.RELIC -> { if (q.n() == 0) RELICS.remove(q.id()); else RELICS.put(q.id(), new Relic(now, at, q.n())); }
            case Net.EAT -> EATS.computeIfAbsent(q.id(), k -> new ArrayList<>()).add(new Eat(now + (int) q.a(), at, q.b() > 0, q.n()));
            case Net.WAVE, Net.JET, Net.SHELL, Net.TOW -> Water.cue(q, at, now);
            case Net.SURGE -> Water.cue(q, at, now);
            case Net.BEAST -> { if (q.id() >= com.messickmedia.cursed.Plants.B_BALL) Grove.cue(q, at, now); else if (q.id() >= com.messickmedia.cursed.Vow.B_HAND) Vows.cue(q, at, now); else Menagerie.cue(q, at, now); }
            case Net.BOLTS, Net.SPIKES -> Menagerie.cue(q, at, now);
            default -> VORTEX.put(q.id(), now);
        }
    }

    static void tick(int now) {
        Water.tick(now);
        Menagerie.tick(now);
        Vows.tick(now);
        Grove.tick(now);
        SERPENTS.removeIf(s -> now - s.start > s.life);
        FLIES.removeIf(s -> now - s.start > s.life);
        GATES.removeIf(s -> now - s.start > s.life);
        RELICS.values().removeIf(s -> now - s.start > s.life);
        EATS.values().removeIf(l -> { l.removeIf(s -> now - s.start > s.life); return l.isEmpty(); });
        VORTEX.values().removeIf(s -> now - s > Manipulation.WIND);
    }

    static void clear() {
        Water.clear();
        Menagerie.clear();
        Vows.clear();
        Grove.clear();
        SERPENTS.clear();
        FLIES.clear();
        GATES.clear();
        RELICS.clear();
        EATS.clear();
        VORTEX.clear();
    }

    static float hash(int i) { return Mth.frac(Mth.sin(i * 12.9898F) * 43758.547F); }

    static int light(Vec3 at) {
        int l = LevelRenderer.getLightColor(Minecraft.getInstance().level, BlockPos.containing(at));
        return Fx.domainTime() > Fx.burst() ? LightTexture.pack(Math.max(11, LightTexture.block(l)), LightTexture.sky(l)) : l;
    }

    private static int tint(float r, float g, float b) { return 0xFF000000 | (int) (r * 255) << 16 | (int) (g * 255) << 8 | (int) (b * 255); }

    /** Stands a piece at a place relative to the eye, looking along yaw and pitch, the way mobs are stood up. */
    static void stand(PoseStack ps, double x, double y, double z, float yaw, float pitch, float roll, float size) {
        ps.pushPose();
        ps.translate(x, y, z);
        ps.mulPose(Axis.YP.rotationDegrees(180 - yaw));
        ps.mulPose(Axis.XP.rotationDegrees(-pitch));
        ps.mulPose(Axis.ZP.rotationDegrees(roll));
        ps.scale(-size, -size, size);
    }

    private static float yaw(Vec3 d) { return (float) Math.toDegrees(Math.atan2(-d.x, d.z)); }
    private static float pitch(Vec3 d) { return (float) -Math.toDegrees(Math.atan2(d.y, d.horizontalDistance())); }

    // ---------------------------------------------------------------- in the world
    static void world(Vec3 cam, float now) {
        if (Water.none() && Menagerie.none() && Vows.none() && Grove.none() && SERPENTS.isEmpty() && FLIES.isEmpty() && GATES.isEmpty() && RELICS.isEmpty() && Fx.RIVERS.isEmpty()) return;
        MultiBufferSource.BufferSource b = Minecraft.getInstance().renderBuffers().bufferSource();
        PoseStack ps = new PoseStack();
        BoxModel.Kit relic = BoxModel.Kit.of("relic");
        for (Gate g : GATES) {
            float t = now - g.start, open = Mth.clamp(t / 5, 0, 1), shut = Mth.clamp((g.life - t) / 5, 0, 1), k = (1 - (1 - open) * (1 - open)) * shut;
            if (k < 0.02F) continue;
            Vec3 at = g.at.subtract(cam);
            (g.sort == 1 ? BoxModel.Kit.of("tide") : g.sort == 2 ? BoxModel.Kit.of("shade") : relic).rest();
            // turned in steps of a sixteenth: pixels should not swim
            stand(ps, at.x, at.y, at.z, g.yaw, g.pitch, Math.round(t * 0.9F) * 11.25F, g.size / 1.7F * k);
            if (g.sort == 2) BoxModel.Kit.of("shade").draw("pool", ps, b, light(g.at), -1, false);
            else if (g.sort == 1) BoxModel.Kit.of("tide").draw("pool", ps, b, light(g.at), -1, false);
            else relic.draw("gate", ps, b, light(g.at), -1, true);
            ps.popPose();
        }
        for (Relic r : RELICS.values()) {
            float t = now - r.start, k = Mth.clamp(t / 6, 0, 1) * Mth.clamp((r.life - t) / 20, 0, 1);
            Vec3 at = r.at.subtract(cam);
            relic.rest();
            stand(ps, at.x, at.y + Mth.sin(t * 0.09F) * 0.08F, at.z, t * 4, 0, 0, 0.8F * k);
            relic.draw("orb", ps, b, light(r.at), -1, false);
            ps.popPose();
        }
        relic.flush(b);
        if (!FLIES.isEmpty()) flies(ps, b, cam, now);
        for (Serpent s : SERPENTS) serpent(ps, b, cam, s, now);
        for (Fx.River r : Fx.RIVERS) river(ps, b, cam, r, now);
        Water.world(ps, b, cam, now);
        Menagerie.world(ps, b, cam, now);
        Grove.world(ps, b, cam, now);
        Vows.world(ps, b, cam, now);
        BoxModel.Kit.of("shade").flush(b);
        BoxModel.Kit.of("tide").flush(b);
    }

    private static void flies(PoseStack ps, MultiBufferSource.BufferSource b, Vec3 cam, float now) {
        BoxModel.Kit k = null;
        for (Fly f : FLIES) {
            int sort = f.seed / 1000;                                                                // 0 what Geto sends, 1 fish, 2 sharks
            BoxModel.Kit was = k;
            k = BoxModel.Kit.of(sort == 0 ? "flyer" : sort == 1 ? "fish" : sort == 3 ? "plant" : "shark");
            if (was != null && was != k) was.flush(b);
            float t = now - f.start, u = Mth.clamp(t / f.life, 0, 1);
            var e = f.target == 0 ? null : Minecraft.getInstance().level.getEntity(f.target);
            Vec3 to = e != null ? e.getBoundingBox().getCenter() : f.to;
            Vec3 at = along(f, to, u), d = along(f, to, Math.min(1, u + 0.05F)).subtract(along(f, to, Math.max(0, u - 0.05F))), q = at.subtract(cam);
            k.rest();
            if (sort == 3) {                                                                         // a seed, spinning
                stand(ps, q.x, q.y, q.z, yaw(d), pitch(d), t * 34, 1.0F * Math.min(1, 0.5F + t * 0.2F));
                k.draw("bud", ps, b, light(at), -1, true);
                ps.popPose();
                continue;
            }
            if (sort > 0) {
                BoxModel.turn(k.p.get("tail"), 0, Mth.sin(t * 1.9F + f.seed) * 30, 0);
                if (sort == 2) BoxModel.turn(k.p.get("tail2"), 0, Mth.sin(t * 1.9F + f.seed - 0.9F) * 26, 0);
            } else for (int i = -1; i <= 1; i += 2) {
                String s = i < 0 ? "R" : "L";
                BoxModel.turn(k.p.get("wing" + s), 0, 0, i * Mth.sin(t * 2.6F + f.seed) * 42);
                BoxModel.turn(k.p.get("wingb" + s), 0, 0, i * Mth.cos(t * 2.6F + f.seed) * 38);
            }
            BoxModel.turn(k.p.get("jaw"), 10 + 26 * u, 0, 0);
            stand(ps, q.x, q.y, q.z, yaw(d), pitch(d), Mth.sin(t * 0.8F + f.seed) * 20, (sort == 2 ? 1.6F : sort == 1 ? 1.15F : 0.95F) * Math.min(1, 0.4F + t * 0.3F));
            k.draw("body", ps, b, light(at), -1, true);
            ps.popPose();
        }
        if (k != null) k.flush(b);
    }

    private static Vec3 along(Fly f, Vec3 to, float u) {
        Vec3 d = to.subtract(f.at), side = new Vec3(-d.z, 0, d.x).normalize();
        float a = hash(f.seed) * Mth.TWO_PI, far = (float) d.length() * 0.16F, bow = 4 * u * (1 - u);
        return f.at.lerp(to, u).add(side.scale(Mth.cos(a) * far * bow)).add(0, (0.4 + 0.6 * Mth.sin(a)) * far * bow, 0);
    }

    /** Head, then piece after piece on the same line. Only what is between the two holes can be seen. */
    private static void serpent(PoseStack ps, MultiBufferSource.BufferSource b, Vec3 cam, Serpent s, float now) {
        boolean dragon = s.kind == 1;
        BoxModel.Kit k = BoxModel.Kit.of(dragon ? "dragon" : s.kind == 2 ? "eel" : s.kind == 3 ? "snake" : "worm");
        boolean eel = s.kind >= 2;
        float t = now - s.start, head = t * Manipulation.speed(s.kind), size = dragon ? 1.65F : s.kind == 3 ? 1.75F : eel ? 1.5F : 1.2F, gap = size * (dragon ? 8.4F : s.kind == 3 ? 5.4F : eel ? 6.0F : 6.4F) / 16;
        int n = dragon ? 18 : eel ? 16 : 11;
        for (int i = 0; i <= n; i++) {
            float at = head - (i == 0 ? 0 : (dragon ? 0.10F : eel ? -0.12F : -0.08F) + i * gap);
            if (at < 0 || at > s.len) continue;
            Vec3 p = Manipulation.path(s.kind, s.at, s.yaw, s.b, s.len, at), d = Manipulation.path(s.kind, s.at, s.yaw, s.b, s.len, at + 0.3).subtract(Manipulation.path(s.kind, s.at, s.yaw, s.b, s.len, at - 0.3)), q = p.subtract(cam);
            float z = size * Mth.clamp((eel ? 0.6F : 0.35F) + Math.min(at, s.len - at) * 0.6F, 0, 1);
            k.rest();
            int light = light(p);
            stand(ps, q.x, q.y, q.z, yaw(d), pitch(d), dragon ? Mth.sin(at * 0.35F) * 10 : Mth.sin(at * 0.7F) * 8, z);
            if (i == 0) {
                if (dragon) {
                    float near = Mth.clamp(1 - Math.abs(at / s.len - 0.46F) * 4.5F, 0, 1);
                    BoxModel.turn(k.p.get("jaw"), 6 + 34 * near, 0, 0);
                    for (int j = -1; j <= 1; j += 2) BoxModel.turn(k.p.get("whisk" + (j < 0 ? "R" : "L")), Mth.sin(t * 0.5F) * 9, j * (Mth.sin(t * 0.35F) * 12 + 14), 0);
                } else if (eel) BoxModel.turn(k.p.get("jaw"), 8 + 34 * Mth.clamp(1.3F - Math.abs(at / s.len - 0.62F) * 5, 0, 1), 0, 0);
                else {
                    float snap = Math.max(0, Mth.sin(t * 0.9F)) * 26 + 8;
                    BoxModel.turn(k.p.get("fang0"), 0, snap, 0);
                    BoxModel.turn(k.p.get("fang1"), 0, -snap, 0);
                    BoxModel.turn(k.p.get("fang2"), -snap, 0, 0);
                    BoxModel.turn(k.p.get("fang3"), snap, 0, 0);
                }
                k.draw("head", ps, b, light, -1, true);
            } else {
                int c = -1;
                if (dragon) {                                                                    // every color once along the body, pale as mother of pearl
                    int h = Mth.hsvToRgb(Mth.frac(i / 17F), 0.42F, 1);
                    c = 0xFF000000 | h;
                }
                if (!dragon && !eel) for (int j = -1; j <= 1; j += 2) BoxModel.turn(k.p.get("foot" + (j < 0 ? "R" : "L")), 0, Mth.sin(t * 1.6F - i * 1.1F + j) * 24, j * Mth.cos(t * 1.6F - i * 1.1F + j) * 14);
                k.draw(i == n ? "tail" : "seg", ps, b, light, c, false);
                if (dragon && (i == 3 || i == 11)) for (int j = -1; j <= 1; j += 2) {
                    ModelPart limb = k.p.get("limb" + (j < 0 ? "R" : "L"));
                    BoxModel.turn(limb, Mth.sin(t * 0.45F + i + j) * 22, 0, 0);
                    k.draw("limb" + (j < 0 ? "R" : "L"), ps, b, light, c, false);
                }
            }
            ps.popPose();
        }
        k.flush(b);
    }

    /** Bodies by the dozen, thrown: turning about each other, the biggest faces in front. */
    private static void river(PoseStack ps, MultiBufferSource.BufferSource b, Vec3 cam, Fx.River r, float now) {
        float t = now - r.start(), out = 1 - (float) Math.pow(1 - Mth.clamp(t / (r.horde() ? 12 : 8), 0, 1), r.horde() ? 1.8 : 2), gone = Pipeline.ss(r.life() - 12, r.life(), t);
        if (t < 0 || gone >= 1) return;
        BoxModel.Kit k = BoxModel.Kit.of(r.horde() ? "horde" : "souls");
        Vec3 d = Vec3.directionFromRotation(r.pitch(), r.yaw()), side = new Vec3(-Mth.cos(r.yaw() * Mth.DEG_TO_RAD), 0, -Mth.sin(r.yaw() * Mth.DEG_TO_RAD)), up = side.cross(d);
        float len = r.len() * out;
        int n = (int) ((r.horde() ? 40 : 22) + r.len() * (r.horde() ? 3.2F : 2.4F)), tip = r.horde() ? 11 : 8;
        if (Settings.low()) n /= 2;
        for (int i = 0; i < n + tip; i++) {
            boolean front = i >= n;
            float u = front ? 1 : Mth.frac(i / (float) n + t * 0.055F), w = (r.horde() ? 0.55F + 1.45F * (float) Math.pow(u, 0.7) : 0.22F + 0.88F * (float) Math.pow(u, 0.65)) * (0.4F + 0.6F * out);
            float a = i * 2.4F + u * (r.horde() ? 9 : 5) + now * (r.horde() ? 0.30F : 0.17F), rad = w * (front ? 0.25F + 0.55F * hash(i) : 0.22F + 0.78F * hash(i));
            float z = (r.horde() ? 1.5F : 1.15F) * (0.55F + 0.65F * u) * (0.75F + 0.5F * hash(i + 50)) * (front ? 1.35F : 1) * (1 - gone) * Math.min(1, u * 9 + 0.2F);
            Vec3 p = r.at().add(d.scale(len * u + (front ? hash(i + 9) * 0.6 : 0))).add(side.scale(Mth.cos(a) * rad)).add(up.scale(Mth.sin(a) * rad)), q = p.subtract(cam);
            int kind = (int) (hash(i + 77) * (front ? 3 : 5));
            k.rest();
            stand(ps, q.x, q.y, q.z, r.yaw() + Mth.cos(a) * 24 + (kind > 2 ? hash(i) * 90 : 0), r.pitch() - Mth.sin(a) * 24 + (kind > 2 ? 80 : 0), a * 30 + hash(i + 3) * 90, z);
            k.draw("b" + kind, ps, b, light(p), -1, kind < 3);
            ps.popPose();
        }
        k.flush(b);
    }

    // ---------------------------------------------------------------- on him
    private static void on(PoseStack ps, ModelPart p, boolean low, Runnable r) {
        ps.pushPose();
        p.translateAndRotate(ps);
        if (low) Bend.follow(ps, p);
        r.run();
        ps.popPose();
    }

    /** The arm that is a blade, the shape he has when he is most himself, and whatever is in his hands. */
    static void himself(PoseStack ps, MultiBufferSource b, int light, PlayerModel<AbstractClientPlayer> m, AbstractClientPlayer e, Net.Look l) {
        String move = Poses.TRACKS.get(e.getId()) instanceof Poses.Track k ? k.move : "";
        float t = Poses.progress(e.getId()), now = Fx.now();
        if (l.form()) plates(ps, b, light, m, now);
        if (move.equals("armblade")) {
            float g = Pipeline.ss(1, 6, t) * (1 - Pipeline.ss(12, 18, t));
            if (g > 0.03F) on(ps, m.rightArm, true, () -> {
                BoxModel.Kit k = BoxModel.Kit.of("armblade");
                k.rest();
                ps.translate(-1 / 16F, 9 / 16F, 0);
                ps.mulPose(Axis.YP.rotationDegrees(62));
                ps.scale(0.7F + 0.3F * g, 0.15F + 1.25F * g, 0.5F + 0.6F * g);
                k.draw("blade", ps, b, light, -1, true);
            });
        } else if (move.equals("reshape") && !Poses.inside) {
            float g = Pipeline.ss(1, 5, t) * (1 - Pipeline.ss(12, 20, t));
            if (g > 0.03F) {
                BoxModel.Kit k = BoxModel.Kit.of("souls");
                Vector3f c = Flames.palm(ps, m.body, 0, 7);
                PoseStack q = new PoseStack();
                for (int i = 0; i < 9; i++) {                                                       // for a moment he is only stuff
                    float a = i * 2.4F + t * 0.2F, w = 0.34F + 0.08F * Mth.sin(t * 0.7F + i * 1.9F);
                    k.rest();
                    stand(q, c.x + Mth.cos(a) * w * g, c.y + (i - 4) * 0.19F * g, c.z + Mth.sin(a) * w * g, a * 57, 0, Mth.sin(t * 0.5F + i) * 25, g * (0.95F + 0.2F * Mth.sin(t * 0.9F + i)));
                    k.draw(i % 3 == 0 ? "b1" : "b4", q, b, light, -1, i % 3 == 0);
                    q.popPose();
                }
            }
        } else if (move.equals("fuse") && t < 12 || move.equals("repel") && t < 14) {
            float g = Pipeline.ss(1, 12, t);
            Vector3f c = new Vector3f(Flames.palm(ps, m.rightArm, -1, 12)).add(Flames.palm(ps, m.leftArm, 1, 12)).mul(0.5F).add(e.getViewVector(1).toVector3f().mul(0.2F));
            BoxModel.Kit k = BoxModel.Kit.of("souls");
            PoseStack q = new PoseStack();
            int n = move.equals("fuse") ? 3 : 6;
            for (int i = 0; i < n; i++) {
                float a = i * Mth.TWO_PI / n + t * (0.3F + 0.4F * g), w = (move.equals("fuse") ? 0.26F : 0.34F) * (1.25F - 0.6F * g);
                k.rest();
                stand(q, c.x + Mth.cos(a) * w, c.y + Mth.sin(a * 1.3F) * w * 0.7F, c.z + Mth.sin(a) * w, a * 57, 0, t * 12, (0.35F + 0.45F * g) * (Poses.inside ? 0.7F : 1));
                k.draw("b" + i % 3, q, b, light, -1, true);
                q.popPose();
            }
        }
        if (move.equals("vowcut")) {
            float g = Pipeline.ss(0, 2, t) * (1 - Pipeline.ss(26, 30, t));
            if (g > 0.05F) on(ps, m.rightArm, true, () -> {
                BoxModel.Kit k = BoxModel.Kit.of("vow");
                k.rest();
                ps.translate(-1 / 16F, 10 / 16F, 0);
                ps.scale(g, g, 1.05F * g);
                k.draw("sword", ps, b, light, -1, false);
            });
        } else if (move.equals("bloombeam")) {
            float g = Pipeline.ss(1, 9, t) * (1 - Pipeline.ss(46, 52, t)), open = Pipeline.ss(10, 26, t);
            if (g > 0.05F) on(ps, m.leftArm, true, () -> {
                BoxModel.Kit k = BoxModel.Kit.of("bloom");
                k.rest();
                for (int i = 0; i < 8; i++) BoxModel.turn(k.p.get("pet" + i), -(Mth.lerp(open, 4, 58) + (i % 2) * 8 + 3 * Mth.sin(t * 0.5F + i)), 0, 0);
                ps.translate(1 / 16F, 1 / 16F, 0);
                ps.scale(0.9F + 0.15F * g, g, 0.9F + 0.15F * g);
                k.draw("wrap", ps, b, light, -1, false);
                k.draw("cup", ps, b, Math.max(light, open > 0.6F ? 15728880 : light), -1, false);
            });
        }
        if (move.equals("reef") && t > 5 && t < 30) {                                           // the first drops of a sea
            float g = Pipeline.ss(5, 24, t);
            Vector3f c = new Vector3f(Flames.palm(ps, m.rightArm, -1, 11)).add(Flames.palm(ps, m.leftArm, 1, 11)).mul(0.5F).add(e.getViewVector(1).toVector3f().mul(0.18F));
            BoxModel.Kit k = BoxModel.Kit.of("tide");
            PoseStack q = new PoseStack();
            for (int i = 0; i < 11; i++) {
                float a = i * 2.4F + t * 0.45F, w = 0.42F - 0.10F * g;
                k.rest();
                stand(q, c.x + Mth.cos(a) * w, c.y + (i % 5 - 2) * 0.10F, c.z + Mth.sin(a) * w, (float) Math.toDegrees(a), 0, t * 14, 0.05F + 0.06F * g);
                k.draw(i % 5 == 0 ? "foam" : "sea", q, b, 15728880, -1, false);
                q.popPose();
            }
        }
        eat(ps, b, light, m, e, now);
        vortex(ps, b, light, m, e, now);
    }

    private static void plates(PoseStack ps, MultiBufferSource b, int light, PlayerModel<AbstractClientPlayer> m, float now) {
        BoxModel.Kit k = BoxModel.Kit.of("plates");
        k.rest();
        for (int i = 1; i <= 3; i++) BoxModel.turn(k.p.get(i == 1 ? "tail" : "tail" + i), Mth.sin(now * 0.12F - i * 0.7F) * 6, Mth.sin(now * 0.15F - i * 0.8F) * (6 + i * 5), 0);
        if (!Poses.inside) {
            on(ps, m.body, false, () -> {
                k.draw("chest", ps, b, light, -1, false);
                k.draw("tail", ps, b, light, -1, false);
            });
            on(ps, m.rightLeg, true, () -> k.draw("legR", ps, b, light, -1, false));
            on(ps, m.leftLeg, true, () -> k.draw("legL", ps, b, light, -1, false));
        }
        on(ps, m.rightArm, false, () -> k.draw("shoulderR", ps, b, light, -1, false));
        on(ps, m.leftArm, false, () -> k.draw("shoulderL", ps, b, light, -1, false));
        on(ps, m.rightArm, true, () -> k.draw("foreR", ps, b, light, -1, false));
        on(ps, m.leftArm, true, () -> k.draw("foreL", ps, b, light, -1, false));
    }

    /** From where the curse stood into his palm, and from there into his mouth. */
    private static void eat(PoseStack ps, MultiBufferSource b, int light, PlayerModel<AbstractClientPlayer> m, AbstractClientPlayer e, float now) {
        List<Eat> l = EATS.get(e.getId());
        if (l == null) return;
        Vec3 cam = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
        Vector3f hand = Flames.palm(ps, m.rightArm, -1, 13), mouth = Flames.palm(ps, m.head, 0, -2).add(e.getViewVector(1).toVector3f().mul(0.30F));
        BoxModel.Kit k = BoxModel.Kit.of("relic");
        for (Eat q : l) {
            float t = now - q.start;
            if (t < 0 || t > (q.quick ? 11 : 24)) continue;
            float u = Pipeline.ss(0, q.quick ? 11 : 11, t), z = q.quick ? 0.7F * (1 - u * 0.8F) : Mth.clamp(t / 3, 0, 1) * Mth.lerp(u, 1.0F, 0.42F) * (1 - Pipeline.ss(20, 23.5F, t));
            Vector3f at = q.from.subtract(cam).toVector3f().lerp(hand, u * u);
            at.y += Mth.sin(u * Mth.PI) * 0.5F;
            if (!q.quick) at.lerp(mouth, Pipeline.ss(12, 18, t));
            PoseStack s = new PoseStack();
            k.rest();
            stand(s, at.x, at.y, at.z, t * 22, t * 9, 0, z);
            k.draw("orb", s, b, light, -1, false);
        }
    }

    /** All of them at once, round and round over his hand until there is no room left between them. */
    private static void vortex(PoseStack ps, MultiBufferSource b, int light, PlayerModel<AbstractClientPlayer> m, AbstractClientPlayer e, float now) {
        if (!(VORTEX.get(e.getId()) instanceof Integer start)) return;
        float t = now - start, big = 0.25F + 1.05F * Mth.clamp(t / 28, 0, 1), press = Pipeline.ss(26, 31, t);
        Vector3f c = Flames.palm(ps, m.rightArm, -1, 12).add(0, big * 0.9F + 0.35F, 0);
        if (Poses.inside) c.add(0, 0.6F, 0);
        big *= 1 - 0.35F * press;
        PoseStack q = new PoseStack();
        BoxModel.Kit relic = BoxModel.Kit.of("relic"), k = BoxModel.Kit.of("horde");
        relic.rest();
        stand(q, c.x, c.y, c.z, now * 14, 20, 0, big * 2.1F);
        relic.draw("orb", q, b, light, -1, false);
        q.popPose();
        int n = Settings.low() ? 30 : 58;
        for (int i = 0; i < n; i++) {
            float born = i * 22F / n, in = Pipeline.ss(born, born + 11, t);
            if (t < born) break;
            float a = i * 2.4F + now * 0.34F + in * 5, r = Mth.lerp(in, 5.2F, big * (0.75F + 0.4F * hash(i))), lat = (hash(i + 7) - 0.5F) * 2.2F;
            float x = Mth.cos(a) * Mth.cos(lat) * r, z = Mth.sin(a) * Mth.cos(lat) * r, y = Mth.sin(lat) * r * Mth.lerp(in, 0.35F, 0.9F);
            k.rest();
            stand(q, c.x + x, c.y + y, c.z + z, (float) Math.toDegrees(a), -lat * 30, i * 40, Math.min(1, (t - born) / 3) * (0.62F + 0.5F * hash(i + 21)));
            k.draw("b" + (int) (hash(i + 77) * 5), q, b, light, -1, true);
            q.popPose();
        }
    }
}
