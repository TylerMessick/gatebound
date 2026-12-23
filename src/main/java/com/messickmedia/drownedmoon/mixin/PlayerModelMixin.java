package com.messickmedia.drownedmoon.mixin;

import net.minecraft.client.model.PlayerModel;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.messickmedia.drownedmoon.client.Poses;

@Mixin(PlayerModel.class)
public abstract class PlayerModelMixin {
    @Inject(method = "setupAnim(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V", at = @At("TAIL"))
    private void drownedmoon$pose(LivingEntity e, float a, float b, float c, float d, float f, CallbackInfo ci) {
        Poses.apply((PlayerModel<?>) (Object) this, e);
    }
}
