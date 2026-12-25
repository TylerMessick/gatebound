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
import com.messickmedia.cursed.curse.Shade;

/** The shadows that stay with him. They come up through the floor and go back down through it. */
final class ShadeRenderer extends MobRenderer<Shade, ShadeRenderer.Body> {
    static final String[] KINDS = {"houndw", "houndk", "totality", "tiger", "general", "rika"};
    private static final float[] SIZE = {1.12F, 1.12F, 1.18F, 1.08F, 1.45F, 1.12F}, SHADOW = {0.45F, 0.45F, 0.8F, 0.6F, 1.3F, 0.9F};
    private static final ResourceLocation[] SKIN = new ResourceLocation[6];
    private static final RenderType[] GLOW = new RenderType[6];
    static {
        for (int i = 0; i < 6; i++) {
            SKIN[i] = CursedFlow.id("textures/entity/" + KINDS[i] + ".png");
            GLOW[i] = RenderType.eyes(CursedFlow.id("textures/entity/" + KINDS[i] + "_glow.png"));
        }
    }
    private final Body[] bodies = new Body[6];

    ShadeRenderer(EntityRendererProvider.Context c) {
        super(c, new Body(c.bakeLayer(BoxModel.layer(KINDS[0])), 0), 0.5F);
        bodies[0] = model;
        for (int i = 1; i < 6; i++) bodies[i] = new Body(c.bakeLayer(BoxModel.layer(KINDS[i])), i);
        addLayer(new RenderLayer<>(this) {
            @Override
            public void render(PoseStack ps, MultiBufferSource b, int light, Shade e, float swing, float amount, float pt, float age, float yaw, float pitch) { getParentModel().renderToBuffer(ps, b.getBuffer(GLOW[kind(e)]), 15728640, OverlayTexture.NO_OVERLAY, -1); }
        });
    }

    private static int kind(Shade e) { return Mth.clamp(e.kind(), 0, 5); }
    @Override public ResourceLocation getTextureLocation(Shade e) { return SKIN[kind(e)]; }
    @Override protected float getFlipDegrees(Shade e) { return 0; }

    @Override
    public void render(Shade e, float yaw, float pt, PoseStack ps, MultiBufferSource b, int light) {
        int k = kind(e);
        model = bodies[k];
        float up = Mth.clamp((e.growth + pt) / e.rise(), 0, 1), down = e.sinking() > 0 ? 1 - Mth.clamp((e.sinking() - pt) / (k == 4 ? 30F : k == 5 ? 16F : 10F), 0, 1) : 0;
        up = k == 4 ? up * up * (3 - 2 * up) : 1 - (1 - up) * (1 - up);
        shadowRadius = SHADOW[k] * up * (1 - down);
        ps.pushPose();
        ps.translate(0, -(1 - up + down * down) * (k == 4 ? 6.4 : k == 5 ? 5.0 : 2.4), 0);
        super.render(e, yaw, pt, ps, b, light);
        ps.popPose();
    }

    @Override
    protected void scale(Shade e, PoseStack ps, float pt) {
        float z = SIZE[kind(e)];
        if (e.deathTime > 0) {
            float k = Math.min(1, (e.deathTime + pt) / 18);
            ps.scale(z * (1 + k * 0.4F), z * (1 - k * k), z * (1 + k * 0.4F));                       // runs out over the floor
        } else ps.scale(z, z, z);
    }

    static final class Body extends BoxModel<Shade> {
        private final int kind;

        Body(ModelPart root, int kind) {
            super(root, KINDS[kind]);
            this.kind = kind;
        }

        @Override
        public void setupAnim(Shade e, float swing, float amount, float age, float yaw, float pitch) {
            root.getAllParts().forEach(ModelPart::resetPose);
            if (kind == 5) rika(e, swing, amount, age, yaw, pitch);
            else if (kind == 4) general(e, swing, amount, age, yaw, pitch);
            else hunter(e, swing, amount, age, yaw, pitch);
        }

        /** Trots when slow, gallops when fast, crouches before it springs. */
        private void hunter(Shade e, float swing, float amount, float age, float yaw, float pitch) {
            float t = age - e.swingAt, back = t < 9 ? in(t, 0, 2.5F) * (1 - in(t, 2.5F, 4.5F)) : 0, go = t < 11 ? in(t, 2.5F, 4.5F) * (1 - in(t, 6, 11)) : 0;
            float run = Math.min(1, amount * 1.25F), fast = in(amount, 0.55F, 0.95F), w = swing * (kind >= 2 ? 0.80F : 1.05F), breath = Mth.sin(age * 0.12F), odd = e.getId() * 1.7F, big = kind == 2 ? 0.8F : 1;
            boolean air = !e.onGround();
            float[] ph = {0, Mth.lerp(fast, Mth.PI, 0.5F), Mth.lerp(fast, Mth.PI, Mth.PI + 0.4F), Mth.lerp(fast, 0, Mth.PI + 0.9F)};
            String[] legs = {"fr", "fl", "br", "bl"};
            for (int i = 0; i < 4; i++) {
                boolean front = i < 2;
                float a = w + ph[i], s = Mth.sin(a), c = Mth.cos(a);
                add(legs[i], air ? front ? -52 : 46 : s * (38 + 16 * fast) * run * big + (front ? back * 24 - go * 30 : back * -18 + go * 20), 0, 0);
                add(legs[i] + "2", air ? front ? 26 : 22 : (front ? 1 : -1) * Math.max(0, front ? c : -c) * -(front ? 1 : -1) * -44 * run + (front ? back * -14 : back * 26), 0, 0);
            }
            p.get("body").y += (Mth.sin(w * 2) * 0.7F + fast * Mth.sin(w) * 1.6F) * run + back * 2.2F + breath * 0.15F;
            add("body", (air ? -14 : 0) + fast * Mth.sin(w + 0.6F) * 8 * run + back * -6 + go * 12, 0, Mth.sin(w) * 3 * run * (1 - fast));
            add("neck", back * -16 + go * 22 + breath * 2 - fast * Mth.sin(w + 0.6F) * 6 + pitch * 0.4F, yaw * 0.35F, 0);
            add("head", go * -12 + pitch * 0.4F, yaw * 0.45F, Mth.sin(age * 0.07F + odd) * 4 + (e.hurtTime > 0 ? Mth.sin(e.hurtTime * 2.4F) * 14 : 0) + go * 10 * ((e.swings() & 1) == 0 ? 1 : -1));
            add("jaw", breath * 3 + 3 + back * 34 + go * 6 + run * 5, 0, 0);
            add("tail", breath * 3 - run * 10, Mth.sin(age * 0.23F + odd) * (14 - 6 * run), 0);
            add("tail2", Mth.sin(age * 0.17F + odd) * 5, Mth.sin(age * 0.23F + odd - 0.9F) * 18, 0);
        }

        /** She does not walk. She hangs in the air behind whoever she likes, and then she is somewhere else. */
        private void rika(Shade e, float swing, float amount, float age, float yaw, float pitch) {
            int a = e.act();
            float t = e.actAge + (age - e.tickCount), lands = Shade.LANDS[a], ends = Shade.ENDS[a], run = Math.min(1, amount * 1.4F), bob = Mth.sin(age * 0.09F), breath = Mth.sin(age * 0.13F + 1);
            float back = 0, go = 0, right = 0, left = 0, bite = 0;
            if (a == Shade.RUSH) {                                                                  // one hand after the other, and the teeth at the end
                for (int i = 0; i < Shade.BLOWS.length; i++) {
                    float q = t - Shade.BLOWS[i], w = in(q, -4, 0) * (1 - in(q, 0.5F, 4));
                    if (i == Shade.BLOWS.length - 1) { go = Math.max(go, w); bite = w; }
                    else if (i % 2 == 0) right = Math.max(right, w);
                    else left = Math.max(left, w);
                }
                back = in(t, 26, 31) * (1 - in(t, 32, 34));
            } else if (a != 0) {
                back = in(t, 0, lands - 5) * (1 - in(t, lands - 4, lands));
                go = in(t, lands - 4, lands) * (1 - in(t, lands + 5, ends));
            }
            float one = a == Shade.CUT ? 1 : 0, both = a == Shade.CUT ? 0 : 1, up = 1 - in(age, 2, 22), hurt = e.hurtTime > 0 ? Mth.sin(e.hurtTime * 2.2F) * 5 : 0;
            p.get("body").y += -5 + bob * 1.4F + go * 6 + up * 4;
            add("body", 18 * run + 7 + go * 34 - back * 18 + 16 * Math.max(right, left) + hurt - up * 30, (right - left) * 34 + one * (go * 40 - back * 34), bob * 2);
            add("head", pitch * 0.5F - 12 * run - 6 - go * 22 + back * 14 + up * 40, Mth.clamp(yaw, -60, 60) * 0.8F - (right - left) * 26, Mth.sin(age * 0.05F) * 5 + (go > 0.4F ? Mth.sin(age * 2) * 4 : 0));
            add("jaw", 4 + breath * 3 + 46 * back + 20 * Math.max(right, left) + (a == Shade.RUSH ? 40 * in(t, 27, 32) * (1 - bite) : 0) + 40 * up, 0, 0);
            float swayR = breath * 5, swayL = -breath * 5;
            add("armR", swayR - 8 * run + -118 * right - 150 * back * both - 62 * go * both - one * (70 * back + 88 * go), 0, 10 + 14 * right + one * (62 * back - 30 * go) + 10 * back);
            add("armL", swayL - 8 * run + -118 * left - 150 * back * both - 62 * go * both, 0, -10 - 14 * left - 10 * back);
            add("foreR", -14 - 16 * breath * 0.3F + 22 * right - 24 * back + 16 * go, 0, 0);
            add("foreL", -14 + 16 * breath * 0.3F + 22 * left - 24 * back + 16 * go, 0, 0);
            add("handR", 10 + 6 * bob - 24 * go, 0, 0);
            add("handL", 10 - 6 * bob - 24 * go, 0, 0);
            add("limR", breath * 5 - 40 * go, 0, 0);
            add("limL", -breath * 5 - 40 * go, 0, 0);
            add("tail", 20 * run + bob * 5, 0, Mth.sin(age * 0.11F) * 7);
            add("tail2", 16 * run + Mth.sin(age * 0.09F - 0.8F) * 9, 0, Mth.sin(age * 0.11F - 0.8F) * 11);
            add("tail3", 12 * run + Mth.sin(age * 0.09F - 1.6F) * 13, 0, Mth.sin(age * 0.11F - 1.6F) * 16);
        }

        /** Every step weighs something. The wheel turns an eighth at a time, and only when it has learnt. */
        private void general(Shade e, float swing, float amount, float age, float yaw, float pitch) {
            int a = e.act();
            float t = e.actAge + (age - e.tickCount), lands = Shade.LANDS[a], ends = Shade.ENDS[a];
            float back = a == 0 ? 0 : in(t, 0, lands - 5) * (1 - in(t, lands - 4, lands)), go = a == 0 ? 0 : in(t, lands - 4, lands) * (1 - in(t, lands + 5, ends));
            float run = Math.min(1, amount * 1.5F), w = swing * 0.55F, sn = Mth.sin(w), cs = Mth.cos(w), breath = Mth.sin(age * 0.07F), jolt = e.hurtTime > 0 ? Mth.sin(e.hurtTime * 2.2F) * 3 : 0;
            float rise = 1 - in(age, 22, 46);                                                        // comes up bowed, and then looks at them
            add("legR", sn * 32 * run, 0, 0);
            add("legL", -sn * 32 * run, 0, 0);
            add("shinR", Math.max(0, -cs) * 38 * run, 0, 0);
            add("shinL", Math.max(0, cs) * 38 * run, 0, 0);
            p.get("body").y += Math.abs(cs) * -1.2F * run + breath * 0.15F;
            float turn = 0, lean = 6 * run + breath + jolt;
            if (a == Shade.CUT) { turn = -46 * back + 58 * go; lean += 8 * go; }
            else if (a == Shade.CLEAVE) lean += -16 * back + 34 * go;
            else if (a == Shade.FIST) { lean += -10 * back + 40 * go; turn = 24 * back - 26 * go; }
            else if (a == Shade.LEAP) {
                lean += 20 * back + 26 * go;
                float air = in(t, 7, 11) * (1 - in(t, lands - 2, lands));
                add("legR", -46 * air - 30 * go, 0, 0);
                add("legL", 26 * air - 34 * go, 0, 0);
                add("shinR", 60 * air + 46 * go, 0, 0);
                add("shinL", 44 * air + 50 * go, 0, 0);
                p.get("body").y += 6 * go;
            }
            add("body", lean + 24 * rise, turn, sn * 3 * run);
            add("head", pitch * 0.5F - lean * 0.5F + 26 * rise, Mth.clamp(yaw, -50, 50) * 0.7F - turn * 0.7F, breath * 1.5F);
            float ar = -sn * 22 * run, al = sn * 22 * run;
            if (a == Shade.CUT) {                                                                    // from far behind, all the way across
                add("armR", -62 * back - 84 * go, -30 * back + 24 * go, 78 * back - 26 * go);
                add("foreR", -40 * back + 10 * go, 0, 0);
            } else if (a == Shade.CLEAVE || a == Shade.LEAP) {
                add("armR", -186 * back - 58 * go, 0, 8 * back);
                add("foreR", -36 * back + 12 * go, 0, 0);
                add("armL", a == Shade.LEAP ? -150 * back - 50 * go : -30 * back + 20 * go, 0, 0);
            } else if (a == Shade.FIST) {
                add("armL", -172 * back - 44 * go, 0, -10 * back);
                add("foreL", -50 * back + 14 * go, 0, 0);
                add("armR", 30 * go, 0, 20 * go);
            }
            float idle = 1 - Math.max(back, go);
            add("armR", ar * idle + breath, 0, (4 + breath) * idle);
            add("armL", al * idle - breath, 0, -(4 + breath) * idle);
            add("foreR", -10 * run * idle, 0, 0);
            add("foreL", -18 * run * idle, 0, 0);
            float q = age - e.wheelAt, step = e.wheel() == 0 ? 0 : e.wheel() - 1 + (q < 0 ? 0 : click(q));
            p.get("wheel").zRot += step * 45 * Mth.DEG_TO_RAD;
            p.get("wheel").y += breath * 0.8F - lean * 0.10F;
            p.get("wheel").z += lean * 0.08F;
            float pop = e.wheel() > 0 && q < 14 ? 1 + 0.22F * Mth.sin(Mth.clamp(q / 14, 0, 1) * Mth.PI) : 1;
            p.get("wheel").xScale = p.get("wheel").yScale = pop;
        }

        /** Heavy, late, and a little too far before it drops into place. */
        private static float click(float q) {
            float u = Mth.clamp((q - 1) / 7, 0, 1);
            return u >= 1 ? 1 + 0.07F * (float) Math.exp(-(q - 8) * 0.5F) * Mth.cos((q - 8) * 1.4F) : u * u * u * 1.07F;
        }
    }
}
