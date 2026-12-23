package com.messickmedia.drownedmoon.mixin;

import net.minecraft.client.Camera;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.BlockGetter;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.messickmedia.drownedmoon.client.Fx;

@Mixin(Camera.class)
public abstract class CameraMixin {
    @Shadow
    protected abstract void move(float zoom, float dy, float dx);

    @Inject(method = "setup", at = @At("TAIL"))
    private void drownedmoon$shoulder(BlockGetter level, Entity e, boolean detached, boolean mirrored, float partial, CallbackInfo ci) {
        float s = Fx.shoulder();
        if (detached && !mirrored && s > 0.01F) move(0.3F * s, 0.45F * s, -1.25F * s);
    }
}
