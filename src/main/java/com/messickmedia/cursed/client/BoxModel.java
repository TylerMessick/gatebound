package com.messickmedia.cursed.client;

import java.io.InputStreamReader;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;

import com.messickmedia.cursed.CursedFlow;

/** A body made of boxes, read from the same file its texture was painted from. */
abstract class BoxModel<E extends Entity> extends HierarchicalModel<E> {
    protected final ModelPart root;
    protected final Map<String, ModelPart> p;

    BoxModel(ModelPart root, String n) {
        this.root = root;
        p = parts(root, n);
    }

    @Override public ModelPart root() { return root; }

    static ModelLayerLocation layer(String n) { return new ModelLayerLocation(CursedFlow.id(n), "main"); }

    private static JsonObject read(String n) {
        try (var in = new InputStreamReader(BoxModel.class.getResourceAsStream("/assets/cursedflow/curses/" + n + ".json"))) {
            return JsonParser.parseReader(in).getAsJsonObject();
        } catch (java.io.IOException e) {
            throw new java.io.UncheckedIOException(e);
        }
    }

    static LayerDefinition build(String n) {
        MeshDefinition m = new MeshDefinition();
        Map<String, PartDefinition> made = new HashMap<>();
        made.put("", m.getRoot());
        JsonObject o = read(n);
        for (var e : o.getAsJsonArray("parts")) {
            JsonObject q = e.getAsJsonObject();
            CubeListBuilder c = CubeListBuilder.create();
            for (var b : q.getAsJsonArray("boxes")) {
                float[] v = floats(b.getAsJsonArray());
                c.texOffs((int) v[0], (int) v[1]);
                var flat = v[7] == 0 ? net.minecraft.core.Direction.NORTH : v[5] == 0 ? net.minecraft.core.Direction.WEST : v[6] == 0 ? net.minecraft.core.Direction.UP : null;
                if (flat == null) c.addBox(v[2], v[3], v[4], v[5], v[6], v[7]);
                else c.addBox(v[2], v[3], v[4], v[5], v[6], v[7], java.util.Set.of(flat));                  // a sheet has one side, or its two sides fight over the same pixels
            }
            float[] a = floats(q.getAsJsonArray("at")), r = floats(q.getAsJsonArray("turn"));
            made.put(q.get("name").getAsString(), made.get(q.get("parent").getAsString()).addOrReplaceChild(q.get("name").getAsString(), c, PartPose.offsetAndRotation(a[0], a[1], a[2], r[0] * Mth.DEG_TO_RAD, r[1] * Mth.DEG_TO_RAD, r[2] * Mth.DEG_TO_RAD)));
        }
        return LayerDefinition.create(m, o.get("size").getAsInt(), o.get("size").getAsInt());
    }

    private static Map<String, ModelPart> parts(ModelPart root, String n) {
        Map<String, ModelPart> p = new LinkedHashMap<>();
        for (var e : read(n).getAsJsonArray("parts")) {
            JsonObject q = e.getAsJsonObject();
            String parent = q.get("parent").getAsString(), name = q.get("name").getAsString();
            p.put(name, (parent.isEmpty() ? root : p.get(parent)).getChild(name));
        }
        return p;
    }

    private static float[] floats(JsonArray a) {
        float[] f = new float[a.size()];
        for (int i = 0; i < f.length; i++) f[i] = a.get(i).getAsFloat();
        return f;
    }

    protected void add(String n, float x, float y, float z) { turn(p.get(n), x, y, z); }

    static void turn(ModelPart q, float x, float y, float z) {
        q.xRot += x * Mth.DEG_TO_RAD;
        q.yRot += y * Mth.DEG_TO_RAD;
        q.zRot += z * Mth.DEG_TO_RAD;
    }

    /** Smoothly from 0 to 1 between a and b. */
    protected static float in(float t, float a, float b) {
        float u = Mth.clamp((t - a) / (b - a), 0, 1);
        return u * u * (3 - 2 * u);
    }

    /** Pieces that belong to no entity: grown on a player, thrown, or crawling out of the air. */
    static final class Kit {
        private static final Map<String, Kit> ALL = new HashMap<>();
        final Map<String, ModelPart> p;
        private final RenderType skin, glow;

        private Kit(String n) {
            p = parts(build(n).bakeRoot(), n);
            ResourceLocation t = CursedFlow.id("textures/entity/" + n + ".png");
            skin = n.equals("tide") || n.equals("light") ? RenderType.entityTranslucentCull(t) : RenderType.entityCutoutNoCull(t);
            glow = RenderType.eyes(CursedFlow.id("textures/entity/" + n + "_glow.png"));
        }

        static Kit of(String n) { return ALL.computeIfAbsent(n, Kit::new); }

        private static final String[] NAMES = {"plant", "bloom", "vow", "light", "rika", "shade", "tide", "relic", "worm", "dragon", "eel", "snake", "flyer", "fish", "shark", "horde", "souls", "armblade", "plates", "owl", "ox", "elephant", "toad", "deer", "rabbit"};
        private static int warmed;

        /** One at a time while nothing is happening, so the first use of a move does not stop to read files. */
        static void warm() {
            if (warmed >= NAMES.length) return;
            String n = NAMES[warmed++];
            of(n);
            var t = net.minecraft.client.Minecraft.getInstance().getTextureManager();
            for (String s : new String[]{"", "_glow"}) t.getTexture(CursedFlow.id("textures/entity/" + n + s + ".png"));
        }

        void rest() { p.values().forEach(ModelPart::resetPose); }

        void draw(String part, PoseStack ps, MultiBufferSource b, int light, int color, boolean lit) {
            ModelPart q = p.get(part);
            q.render(ps, b.getBuffer(skin), light, OverlayTexture.NO_OVERLAY, color);
            if (lit) q.render(ps, b.getBuffer(glow), 15728880, OverlayTexture.NO_OVERLAY, -1);
        }

        /** Light only: it adds to what is behind it and hides nothing. */
        void shine(String part, PoseStack ps, MultiBufferSource b, int color) { p.get(part).render(ps, b.getBuffer(glow), 15728880, OverlayTexture.NO_OVERLAY, color); }

        void flush(MultiBufferSource.BufferSource b) {
            b.endBatch(skin);
            b.endBatch(glow);
        }
    }
}
