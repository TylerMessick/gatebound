package com.messickmedia.cursed.client;

import java.io.InputStreamReader;
import java.util.HashMap;
import java.util.Map;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;

import com.messickmedia.cursed.CursedFlow;

/** Who is doing which move, and how far into it he is. */
public final class Poses {
    private Poses() {}

    record Clip(float[] times, String[] ease, float[][] keys, boolean loop, boolean upper, String glow) {
        float length() { return times[times.length - 1]; }
    }

    static final class Track {
        String move = "";
        Clip clip;
        float start, freezeAt, freezeEnd = -99, lost;
        float[] from;
        float w, wO, legs, legsO;
        int rest;

        float time(float now) {
            if (now < freezeEnd) return freezeAt;
            return now - start - lost;
        }
    }

    private static Map<String, Clip> clips;
    static final Map<Integer, Track> TRACKS = new HashMap<>();
    /** Set while the first-person body is drawn. */
    static boolean inside;

    static Map<String, Clip> clips() {
        if (clips != null) return clips;
        clips = new HashMap<>();
        try (var in = new InputStreamReader(Minecraft.getInstance().getResourceManager().open(CursedFlow.id("moves.json")))) {
            for (var e : JsonParser.parseReader(in).getAsJsonObject().entrySet()) {
                JsonObject o = e.getValue().getAsJsonObject();
                JsonArray k = o.getAsJsonArray("keys");
                float[] t = new float[k.size()];
                String[] z = new String[k.size()];
                float[][] v = new float[k.size()][Rig.N];
                for (int i = 0; i < k.size(); i++) {
                    JsonArray a = k.get(i).getAsJsonArray();
                    t[i] = a.get(0).getAsFloat();
                    z[i] = a.get(1).getAsString();
                    for (int j = 0; j < Rig.N; j++) v[i][j] = a.get(j + 2).getAsFloat();
                }
                clips.put(e.getKey(), new Clip(t, z, v, o.get("loop").getAsInt() == 1, o.get("upper").getAsInt() == 1, o.get("glow").getAsString()));
            }
        } catch (java.io.IOException ex) {
            throw new java.io.UncheckedIOException(ex);
        }
        return clips;
    }

    static float ease(float u, String k) {
        return switch (k) {
            case "snap" -> 1 - (1 - u) * (1 - u) * (1 - u);
            case "in" -> u * u;
            case "whip" -> u * u * u;
            case "out" -> 1 - (1 - u) * (1 - u);
            case "lin" -> u;
            default -> u * u * (3 - 2 * u);
        };
    }

    static float[] sample(Clip c, float t) {
        if (c.loop) t = t % c.length();
        int i = 0;
        while (i < c.times.length - 2 && c.times[i + 1] <= t) i++;
        float u = ease(Mth.clamp((t - c.times[i]) / (c.times[i + 1] - c.times[i]), 0, 1), c.ease[i + 1]);
        float[] v = new float[Rig.N];
        for (int j = 0; j < Rig.N; j++) v[j] = Mth.lerp(u, c.keys[i][j], c.keys[i + 1][j]);
        return v;
    }

    private static final float BLEND = 1.7F;

    private static float[] now(Track k, float now) {
        float t = k.time(now);
        float[] v = sample(k.clip, t);
        if (k.from != null && t < BLEND) {
            float u = ease(t / BLEND, "");
            for (int j = 0; j < Rig.N; j++) v[j] = Mth.lerp(u, k.from[j], v[j]);
        }
        return v;
    }

    static void start(int id, String move) {
        Track k = TRACKS.computeIfAbsent(id, i -> new Track());
        float now = Fx.now();
        Clip c = move.isEmpty() ? null : clips().get(move);
        if (c == null) {
            c = clips().get("stance");
            move = "stance";
        }
        if (k.clip != null) {
            k.from = now(k, now);
            for (int j : new int[]{Rig.HY, Rig.LY, Rig.HW}) k.from[j] = c.keys[0][j] + Mth.wrapDegrees(k.from[j] - c.keys[0][j]);
        }
        k.move = move;
        k.clip = c;
        k.start = now;
        k.lost = 0;
        k.freezeEnd = -99;
        k.rest = 0;
    }

    static void stop(int id, int ticks) {
        Track k = TRACKS.get(id);
        if (k == null || k.clip == null) return;
        float now = Fx.now();
        k.freezeAt = k.time(now);
        k.freezeEnd = now + ticks;
        k.lost += ticks;
    }

    /** Which limbs carry the light of the move that is running. */
    static String glow(int id) {
        Track k = TRACKS.get(id);
        return k == null || k.clip == null ? "" : k.clip.glow;
    }

    /** How hard the energy flares because of what he is doing, 0 to 1. */
    static float heat(int id) {
        Track k = TRACKS.get(id);
        if (k == null || k.clip == null || k.clip.loop) return 0;
        float t = k.time(Fx.now());
        return Mth.clamp(t / 3, 0, 1) * Mth.clamp((k.clip.length() - t) / 6, 0, 1);
    }

    static boolean doing(int id, String move) { return TRACKS.get(id) instanceof Track k && k.move.equals(move); }

    static boolean busy(int id) {
        Track k = TRACKS.get(id);
        return k != null && k.clip != null && !k.move.equals("stance");
    }

    static float progress(int id) {
        Track k = TRACKS.get(id);
        return k == null || k.clip == null ? 99 : k.time(Fx.now());
    }

    static void tick() {
        TRACKS.entrySet().removeIf(e -> {
            Track k = e.getValue();
            k.wO = k.w;
            k.legsO = k.legs;
            if (k.clip == null) return true;
            boolean stance = k.move.equals("stance");
            if (!stance && !k.move.equals("block") && k.time(Fx.ticks) >= k.clip.length()) start(e.getKey(), "");
            boolean on = !stance || ++k.rest < 60;
            k.w = Mth.clamp(k.w + (on ? 0.55F : -0.2F), 0, 1);
            k.legs = Mth.clamp(k.legs + (k.clip.upper ? -0.34F : 0.7F), 0, 1);
            return !on && k.w <= 0;
        });
    }

    public static void apply(PlayerModel<?> m, LivingEntity e, float yaw, float pitch) {
        Track k = TRACKS.get(e.getId());
        if (k != null && k.clip != null) {
            float p = Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false);
            float aim = inside ? 0 : Mth.clamp(pitch, -50, 50) * (k.clip.upper ? 0.3F : 1);
            Rig.apply(m, now(k, Fx.now()), Mth.lerp(p, k.wO, k.w), Mth.lerp(p, k.legsO, k.legs), yaw, inside ? 0 : pitch, aim);
        }
        boolean hide = inside && e == Minecraft.getInstance().player;
        m.head.skipDraw = m.hat.skipDraw = m.body.skipDraw = m.jacket.skipDraw = hide;
    }

    public static void hand(PlayerModel<?> m, HumanoidArm side, PoseStack ps) { Bend.follow(ps, side == HumanoidArm.RIGHT ? m.rightArm : m.leftArm); }
}
