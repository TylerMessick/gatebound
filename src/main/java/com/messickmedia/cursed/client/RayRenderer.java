package com.messickmedia.cursed.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.EyesLayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

import com.messickmedia.cursed.CursedFlow;
import com.messickmedia.cursed.curse.Ray;

final class RayRenderer extends MobRenderer<Ray, RayRenderer.Body> {
    private static final ResourceLocation SKIN = CursedFlow.id("textures/entity/ray.png");
    private static final RenderType GLOW = RenderType.eyes(CursedFlow.id("textures/entity/ray_glow.png"));

    RayRenderer(EntityRendererProvider.Context c) {
        super(c, new Body(c.bakeLayer(BoxModel.layer("ray"))), 1.3F);
        addLayer(new EyesLayer<>(this) { @Override public RenderType renderType() { return GLOW; } });
    }

    @Override public ResourceLocation getTextureLocation(Ray e) { return SKIN; }

    @Override
    protected void setupRotations(Ray e, PoseStack ps, float age, float yaw, float pt, float scale) {
        super.setupRotations(e, ps, age, yaw, pt, scale);
        ps.translate(0, 0.35, 0);
        ps.mulPose(Axis.XP.rotationDegrees(-Mth.lerp(pt, e.xRotO, e.getXRot())));
        ps.mulPose(Axis.ZP.rotationDegrees(-Mth.lerp(pt, e.bankO, e.bank)));
        ps.translate(0, -0.35, 0);
    }

    @Override protected void scale(Ray e, PoseStack ps, float pt) { float g = Math.min(1, (e.tickCount + pt) / 7) * 1.35F; ps.scale(g, g, g); }

    static final class Body extends BoxModel<Ray> {
        Body(ModelPart root) { super(root, "ray"); }

        @Override
        public void setupAnim(Ray e, float swing, float amount, float age, float yaw, float pitch) {
            root.getAllParts().forEach(ModelPart::resetPose);
            float w = age * 0.16F, much = 13 + Math.min(1, amount) * 9;                          // one slow wave, running out to the tips
            for (int i = 0; i < 2; i++) {
                String s = i == 0 ? "R" : "L";
                float side = i == 0 ? 1 : -1;
                add("wing" + s, 0, 0, side * Mth.sin(w) * much);
                add("wing2" + s, 0, 0, side * Mth.sin(w - 0.9F) * much * 1.2F);
                add("wing3" + s, 0, 0, side * Mth.sin(w - 1.8F) * much * 1.4F);
                add("lobe" + s, Mth.sin(w * 1.3F + i) * 6, 0, 0);
            }
            p.get("body").y += Mth.sin(w - 1.4F) * 0.7F;
            add("tail", Mth.sin(w - 1) * 5, Mth.sin(w * 0.6F) * 6, 0);
            add("tail2", Mth.sin(w - 1.8F) * 8, Mth.sin(w * 0.6F - 0.8F) * 10, 0);
            add("tail3", Mth.sin(w - 2.6F) * 10, Mth.sin(w * 0.6F - 1.6F) * 14, 0);
        }
    }
}
