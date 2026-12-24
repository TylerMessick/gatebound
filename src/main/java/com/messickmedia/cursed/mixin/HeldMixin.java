package com.messickmedia.cursed.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.layers.ItemInHandLayer;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.messickmedia.cursed.client.Fx;

/** What he has thrown is not in his hand. */
@Mixin(ItemInHandLayer.class)
public abstract class HeldMixin {
    @Inject(method = "renderArmWithItem", at = @At("HEAD"), cancellable = true)
    private void cursed$thrown(LivingEntity e, ItemStack s, ItemDisplayContext c, HumanoidArm arm, PoseStack ps, MultiBufferSource b, int light, CallbackInfo ci) {
        if (arm == e.getMainArm() && Fx.thrown(e.getId())) ci.cancel();
    }
}
