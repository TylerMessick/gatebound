package com.messickmedia.cursed.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.messickmedia.cursed.client.Poses;
import com.messickmedia.cursed.client.Rig;

@Mixin(PlayerModel.class)
public abstract class PlayerModelMixin {
    @Inject(method = "setupAnim(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V", at = @At("HEAD"))
    private void cursed$reset(LivingEntity e, float a, float b, float c, float d, float f, CallbackInfo ci) { Rig.reset((PlayerModel<?>) (Object) this); }

    @Inject(method = "setupAnim(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V", at = @At("TAIL"))
    private void cursed$pose(LivingEntity e, float swing, float amount, float age, float yaw, float pitch, CallbackInfo ci) {
        if (age != 0) Poses.apply((PlayerModel<?>) (Object) this, e, yaw, pitch);        // age 0: the bare first-person arm
    }

    @Inject(method = "translateToHand", at = @At("TAIL"))
    private void cursed$hand(HumanoidArm side, PoseStack ps, CallbackInfo ci) { Poses.hand((PlayerModel<?>) (Object) this, side, ps); }
}
