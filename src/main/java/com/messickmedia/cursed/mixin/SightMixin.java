package com.messickmedia.cursed.mixin;

import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.messickmedia.cursed.client.ClientEvents;

/** The Six Eyes see who is there, whatever stands between. */
@Mixin(Minecraft.class)
public abstract class SightMixin {
    @Inject(method = "shouldEntityAppearGlowing", at = @At("HEAD"), cancellable = true)
    private void cursed$sight(Entity e, CallbackInfoReturnable<Boolean> ci) { if (ClientEvents.sees(e)) ci.setReturnValue(true); }
}
