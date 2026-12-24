package com.messickmedia.cursed.mixin;

import net.minecraft.client.Camera;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.BlockGetter;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.messickmedia.cursed.client.FilmClient;
import com.messickmedia.cursed.client.Fx;

@Mixin(Camera.class)
public abstract class CameraMixin {
    @Shadow protected abstract void move(float zoom, float dy, float dx);
    @Shadow protected abstract void setPosition(double x, double y, double z);
    @Shadow protected abstract void setRotation(float yaw, float pitch);

    @Inject(method = "setup", at = @At("TAIL"))
    private void cursed$shoulder(BlockGetter level, Entity e, boolean detached, boolean mirrored, float partial, CallbackInfo ci) {
        double[] film = FilmClient.camera(partial);
        if (film != null && detached) {
            setPosition(film[0], film[1], film[2]);
            setRotation((float) film[3], (float) film[4]);
            return;
        }
        float s = Fx.shoulder();
        if (detached && !mirrored && s > 0.01F) move(-0.2F * s, 0.35F * s, -0.9F * s);
    }
}
