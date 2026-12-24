package com.messickmedia.cursed.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.EyesLayer;
import net.minecraft.resources.ResourceLocation;

import com.messickmedia.cursed.CursedFlow;
import com.messickmedia.cursed.curse.Curse;

final class CurseRenderer extends MobRenderer<Curse, CurseModel> {
    private final ResourceLocation skin;

    CurseRenderer(EntityRendererProvider.Context c, String n, float shadow) {
        super(c, new CurseModel(c.bakeLayer(CurseModel.layer(n)), n), shadow);
        skin = CursedFlow.id("textures/entity/" + n + ".png");
        RenderType glow = RenderType.eyes(CursedFlow.id("textures/entity/" + n + "_glow.png"));
        addLayer(new EyesLayer<>(this) {
            @Override public RenderType renderType() { return glow; }
        });
    }

    @Override public ResourceLocation getTextureLocation(Curse e) { return skin; }

    /** They do not fall over: they come apart and are gone. */
    @Override protected float getFlipDegrees(Curse e) { return 0; }

    @Override
    protected void scale(Curse e, PoseStack ps, float pt) {
        if (e.deathTime <= 0) return;
        float k = Math.min(1, (e.deathTime + pt) / 16);
        ps.scale(1 - k * 0.85F, 1 + k * 0.5F - k * k * 1.2F, 1 - k * 0.85F);
    }
}
