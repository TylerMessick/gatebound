package com.messickmedia.cursed.client;

import java.io.InputStreamReader;
import java.util.HashMap;
import java.util.Map;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.util.Mth;

import com.messickmedia.cursed.CursedFlow;
import com.messickmedia.cursed.curse.Curse;

/** The curses' bodies, built from the same file their textures were painted from, and moved by hand. */
final class CurseModel extends HierarchicalModel<Curse> {
    private final ModelPart root;
    private final Map<String, ModelPart> p = new HashMap<>();
    private final int kind;

    static ModelLayerLocation layer(String n) { return new ModelLayerLocation(CursedFlow.id(n), "main"); }

    static LayerDefinition build(String n) {
        MeshDefinition m = new MeshDefinition();
        Map<String, PartDefinition> made = new HashMap<>();
        made.put("", m.getRoot());
        try (var in = new InputStreamReader(CurseModel.class.getResourceAsStream("/assets/cursedflow/curses/" + n + ".json"))) {
            JsonObject o = JsonParser.parseReader(in).getAsJsonObject();
            for (var e : o.getAsJsonArray("parts")) {
                JsonObject q = e.getAsJsonObject();
                CubeListBuilder c = CubeListBuilder.create();
                for (var b : q.getAsJsonArray("boxes")) {
                    float[] v = floats(b.getAsJsonArray());
                    c.texOffs((int) v[0], (int) v[1]).addBox(v[2], v[3], v[4], v[5], v[6], v[7]);
                }
                float[] a = floats(q.getAsJsonArray("at")), r = floats(q.getAsJsonArray("turn"));
                made.put(q.get("name").getAsString(), made.get(q.get("parent").getAsString()).addOrReplaceChild(q.get("name").getAsString(), c, PartPose.offsetAndRotation(a[0], a[1], a[2], r[0] * Mth.DEG_TO_RAD, r[1] * Mth.DEG_TO_RAD, r[2] * Mth.DEG_TO_RAD)));
            }
            return LayerDefinition.create(m, o.get("size").getAsInt(), o.get("size").getAsInt());
        } catch (java.io.IOException e) {
            throw new java.io.UncheckedIOException(e);
        }
    }

    private static float[] floats(JsonArray a) {
        float[] f = new float[a.size()];
        for (int i = 0; i < f.length; i++) f[i] = a.get(i).getAsFloat();
        return f;
    }

    CurseModel(ModelPart root, String n) {
        this.root = root;
        kind = n.equals("wretch") ? 0 : n.equals("gaunt") ? 1 : 2;
        try (var in = new InputStreamReader(CurseModel.class.getResourceAsStream("/assets/cursedflow/curses/" + n + ".json"))) {
            for (var e : JsonParser.parseReader(in).getAsJsonObject().getAsJsonArray("parts")) {
                JsonObject q = e.getAsJsonObject();
                String parent = q.get("parent").getAsString(), name = q.get("name").getAsString();
                p.put(name, (parent.isEmpty() ? root : p.get(parent)).getChild(name));
            }
        } catch (java.io.IOException e) {
            throw new java.io.UncheckedIOException(e);
        }
    }

    @Override public ModelPart root() { return root; }

    private void add(String n, float x, float y, float z) {
        ModelPart q = p.get(n);
        q.xRot += x * Mth.DEG_TO_RAD;
        q.yRot += y * Mth.DEG_TO_RAD;
        q.zRot += z * Mth.DEG_TO_RAD;
    }

    private static float in(float t, float a, float b) {
        float u = Mth.clamp((t - a) / (b - a), 0, 1);
        return u * u * (3 - 2 * u);
    }

    @Override
    public void setupAnim(Curse e, float swing, float amount, float age, float yaw, float pitch) {
        root.getAllParts().forEach(ModelPart::resetPose);
        float pt = age - e.tickCount, t = e.actAge + pt, hit = e.lands(), end = e.ends();
        // wind up slowly, strike in three ticks, recover
        float back = e.act() == 0 ? 0 : in(t, 0, hit - 4) * (1 - in(t, hit - 3, hit)), go = e.act() == 0 ? 0 : in(t, hit - 3, hit) * (1 - in(t, hit + 3, end));
        float run = Math.min(1, amount * 1.4F), jolt = e.hurtTime > 0 ? Mth.sin(e.hurtTime * 2.4F) * 14 : 0;
        if (kind == 0) {
            float w = swing * 1.5F;
            String[] arm = {"fr", "fl", "br", "bl"};
            for (int i = 0; i < 4; i++) {
                float ph = w + (i == 0 || i == 3 ? 0 : Mth.PI), side = i % 2 == 0 ? 1 : -1, front = i < 2 ? 1 : -1;
                add(arm[i], Mth.sin(ph) * 42 * run - go * 80 * (front > 0 ? 1 : -0.6F) + back * 30, 0, side * Math.max(0, Mth.cos(ph)) * 24 * run + side * go * 18);
                add(arm[i] + "2", Math.max(0, Mth.cos(ph)) * -34 * run + back * -30 + go * 26, 0, 0);
            }
            p.get("body").y += Mth.sin(w * 2) * 0.8F * run + back * 3.4F + Mth.sin(age * 0.11F) * 0.3F;
            add("body", back * -14 + go * 56 + jolt, Mth.sin(w) * 9 * run, 0);
            add("jaw", -(5 + Mth.sin(age * 0.2F) * 3 + back * 14 + go * 62), 0, 0);
            add("eye", pitch * 0.3F, Mth.clamp(yaw, -35, 35) * 0.6F, 0);
        } else if (kind == 1) {
            float w = swing * 0.7F;
            boolean big = e.act() == 2;
            add("legR", Mth.sin(w) * 36 * run, 0, 0);
            add("legL", -Mth.sin(w) * 36 * run, 0, 0);
            add("shinR", Math.max(0, -Mth.cos(w)) * 40 * run, 0, 0);
            add("shinL", Math.max(0, Mth.cos(w)) * 40 * run, 0, 0);
            add("torso", Mth.sin(age * 0.06F) * 2 + back * -18 + go * (big ? 48 : 26) + jolt, (big ? 0 : back * -28 + go * 34), Mth.sin(w) * 5 * run);
            add("neck", Mth.sin(age * 0.05F) * 5 - back * 26 + go * 20, yaw * 0.25F, Mth.sin(age * 0.037F) * 6);
            add("neck2", Mth.sin(age * 0.05F + 1) * 6 - back * 14 + go * 8, yaw * 0.25F, Mth.sin(age * 0.037F + 1) * 7);
            add("head", pitch * 0.6F + back * 24, yaw * 0.4F, Mth.sin(age * 0.021F) * 14 + (e.hurtTime > 0 ? jolt * 2 : 0));
            for (String s : new String[]{"R", "L"}) {
                float side = s.equals("R") ? 1 : -1, use = big || side > 0 ? 1 : 0.15F;
                add("arm" + s, -Mth.sin(w) * side * 24 * run + use * (big ? -175 * back - 62 * go : -30 * back - 88 * go), use * side * (big ? 0 : back * -40 + go * 30), side * (3 + use * back * (big ? 10 : 46)));
                add("fore" + s, -10 + use * (back * -44 + go * 4), 0, 0);
                add("claw" + s, use * (back * -24 + go * 20) + Mth.sin(age * 0.13F + side) * 5, 0, 0);
            }
        } else {
            float w = swing * 0.9F, breath = Mth.sin(age * 0.09F);
            boolean big = e.act() == 2;
            add("legR", Mth.sin(w) * 34 * run, 0, 0);
            add("legL", -Mth.sin(w) * 34 * run, 0, 0);
            add("body", (big ? back * -20 + go * 24 : back * -10 + go * 26) + jolt * 0.4F, 0, Mth.sin(w) * 6 * run);
            p.get("body").xScale = 1 + breath * 0.02F + (big ? back * 0.16F - go * 0.07F : 0);
            p.get("body").zScale = p.get("body").xScale;
            add("mouthA", 4 + breath * 4 + (big ? back * 6 + go * 38 : back * 12), 0, 0);
            add("mouthB", 4 - breath * 4 + (big ? back * 4 + go * 32 : go * 20), 0, 0);
            add("mouthC", 5 + breath * 3 + (big ? go * 36 : 0), 0, 0);
            for (String s : new String[]{"R", "L"}) {
                float side = s.equals("R") ? 1 : -1;
                add("arm" + s, -Mth.sin(w) * side * 20 * run + (big ? back * 50 - go * 30 : back * 44 - go * 96), 0, side * (6 + (big ? go * 70 : back * 24)));
                add("fist" + s, (big ? 0 : back * -40 + go * 10), 0, 0);
                add("stalk" + s, Mth.sin(age * 0.08F + side) * 9 + pitch * 0.4F, yaw * 0.5F, Mth.cos(age * 0.07F + side) * 8);
            }
        }
    }
}
