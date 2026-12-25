package com.messickmedia.cursed.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

import com.messickmedia.cursed.CursedFlow;
import com.messickmedia.cursed.curse.Remade;

/** What Idle Transfiguration makes of people: three bodies, sewn together, that walk and swing as such bodies would. */
final class RemadeRenderer extends MobRenderer<Remade, RemadeRenderer.Body> {
    static final String[] KINDS = {"stoop", "lank", "isomer"};
    private static final ResourceLocation[] SKIN = new ResourceLocation[3];
    private static final RenderType[] GLOW = new RenderType[3];
    static {
        for (int i = 0; i < 3; i++) {
            SKIN[i] = CursedFlow.id("textures/entity/" + KINDS[i] + ".png");
            GLOW[i] = RenderType.eyes(CursedFlow.id("textures/entity/" + KINDS[i] + "_glow.png"));
        }
    }
    private final Body[] bodies = new Body[3];

    RemadeRenderer(EntityRendererProvider.Context c) {
        super(c, new Body(c.bakeLayer(BoxModel.layer(KINDS[0])), 0), 0.5F);
        bodies[0] = model;
        for (int i = 1; i < 3; i++) bodies[i] = new Body(c.bakeLayer(BoxModel.layer(KINDS[i])), i);
        addLayer(new RenderLayer<>(this) {
            @Override
            public void render(PoseStack ps, MultiBufferSource b, int light, Remade e, float swing, float amount, float pt, float age, float yaw, float pitch) { getParentModel().renderToBuffer(ps, b.getBuffer(GLOW[kind(e)]), 15728640, OverlayTexture.NO_OVERLAY, -1); }
        });
    }

    private static int kind(Remade e) { return Mth.clamp(e.kind(), 0, 2); }

    @Override public ResourceLocation getTextureLocation(Remade e) { return SKIN[kind(e)]; }
    @Override protected float getFlipDegrees(Remade e) { return 0; }

    @Override
    public void render(Remade e, float yaw, float pt, PoseStack ps, MultiBufferSource b, int light) {
        model = bodies[kind(e)];
        super.render(e, yaw, pt, ps, b, light);
    }

    /** They swell out of his hand, and shrink back into nothing. */
    @Override
    protected void scale(Remade e, PoseStack ps, float pt) {
        float g = Mth.clamp((e.growth + pt) / 9F, 0.15F, 1), z = (e.kind() == 2 ? 1.25F : 1) * g, wide = 1 + 0.35F * Mth.sin(g * Mth.PI);
        if (e.deathTime > 0) z *= 1 - 0.85F * Math.min(1, (e.deathTime + pt) / 16);
        ps.scale(z * wide, z * (2 - wide), z * wide);
    }

    static final class Body extends BoxModel<Remade> {
        private final int kind;

        Body(ModelPart root, int kind) {
            super(root, KINDS[kind]);
            this.kind = kind;
        }

        @Override
        public void setupAnim(Remade e, float swing, float amount, float age, float yaw, float pitch) {
            root.getAllParts().forEach(ModelPart::resetPose);
            float t = age - e.swingAt, back = t < 9 ? in(t, 0, 3) * (1 - in(t, 3, 5)) : 0, go = t < 11 ? in(t, 3, 5) * (1 - in(t, 6.5F, 11)) : 0;
            float run = Math.min(1, amount * 1.3F), w = swing * (kind == 1 ? 0.75F : 0.95F), jolt = e.hurtTime > 0 ? Mth.sin(e.hurtTime * 2.4F) * 13 : 0, breath = Mth.sin(age * 0.13F), sn = Mth.sin(w), cs = Mth.cos(w), odd = e.getId() * 1.7F;
            boolean air = !e.onGround();
            float leg = kind == 1 ? 38 : 42;
            add("legR", sn * leg * run + (air ? -30 : 0), 0, 0);
            add("legL", -sn * leg * run + (air ? 20 : 0), 0, 0);
            add("shinR", Math.max(0, -cs) * 46 * run + (air ? 34 : 0), 0, 0);
            add("shinL", Math.max(0, cs) * 46 * run + (air ? 26 : 0), 0, 0);
            p.get("body").y += Math.abs(cs) * -1.1F * run + breath * 0.2F;
            float gnash = 8 + breath * 5 + back * 14 + go * 30;
            add("jaw", kind == 1 ? -gnash : gnash, 0, Mth.sin(age * 0.31F + odd) * 3);
            if (kind == 0) {                                                                     // drags the big one, hits with it from above
                add("body", breath * 2 - back * 22 + go * 24 + jolt, back * 18 - go * 22, sn * 7 * run);
                add("head", pitch * 0.5F + back * 12 - go * 14, yaw * 0.6F, Mth.sin(age * 0.09F + odd) * 7);
                add("armL", -sn * 14 * run - 150 * back - 58 * go, 0, back * -12 + go * 16);
                add("foreL", back * -30 + go * 6 + 6 * run, 0, 0);
                add("armR", sn * 34 * run - go * 20, 0, breath * 4);
                add("foreR", -10 * run + breath * 6, 0, 0);
            } else if (kind == 1) {                                                              // two blades, one after the other
                boolean left = (e.swings() & 1) == 0;
                add("body", 10 * run - back * 14 + go * 26 + jolt, (left ? 1 : -1) * (back * 26 - go * 34), sn * 4 * run);
                add("neck", 0, 0, Mth.sin(age * 0.11F + odd) * 8 - go * 20);
                add("head", yaw * 0.3F, pitch * 0.3F, Mth.sin(age * 0.17F + odd) * 12 + jolt);
                for (int i = 0; i < 2; i++) {
                    float side = i == 0 ? 1 : -1, use = (i == 0) == left ? 1 : 0.2F;
                    String s = i == 0 ? "R" : "L";
                    add("arm" + s, -sn * side * 30 * run + use * (-128 * back - 66 * go), 0, side * (4 + use * back * 34));
                    add("fore" + s, use * (-46 * back + 14 * go) - 8, 0, 0);
                }
                add("arm3", Mth.sin(age * 0.23F + odd) * 14, 0, breath * 8);
                add("fore3", Mth.sin(age * 0.37F + odd) * 18, 0, 0);
            } else {                                                                             // both fists, and the small hands never rest
                boolean left = (e.swings() & 1) == 0;
                add("body", 14 * run - back * 12 + go * 20 + jolt * 0.5F, (left ? 1 : -1) * (back * 30 - go * 44), sn * 5 * run);
                add("head", pitch * 0.5F - go * 14, yaw * 0.5F, breath * 3);
                add("head2", Mth.sin(age * 0.19F + odd) * 8, Mth.sin(age * 0.11F + odd) * 16, Mth.sin(age * 0.16F) * 10);
                for (int i = 0; i < 2; i++) {
                    float side = i == 0 ? 1 : -1, use = (i == 0) == left ? 1 : 0;
                    String s = i == 0 ? "R" : "L";
                    add("arm" + s, -sn * side * 32 * run + use * (52 * back - 92 * go), 0, side * (use * (back * 26 - go * 6) + breath * 2));
                    add("fore" + s, use * (-62 * back + 14 * go) - 16 * run, 0, 0);
                    add("mini" + s, Mth.sin(age * 0.41F + side) * 14 - go * 20, 0, Mth.sin(age * 0.29F + side * 2) * 10);
                    add("minif" + s, Mth.sin(age * 0.53F + side) * 20, 0, 0);
                }
            }
        }
    }
}
