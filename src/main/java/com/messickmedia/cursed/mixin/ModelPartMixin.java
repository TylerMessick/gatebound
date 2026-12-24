package com.messickmedia.cursed.mixin;

import java.util.List;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.model.geom.ModelPart;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.messickmedia.cursed.client.Bend;
import com.messickmedia.cursed.client.Rig;

@Mixin(ModelPart.class)
public abstract class ModelPartMixin implements Rig.Bendy {
    @Shadow @Final private List<ModelPart.Cube> cubes;
    @Unique private float cursed$a, cursed$j;

    @Override public void cursed$bend(float angle, float joint) { cursed$a = angle; cursed$j = joint; }
    @Override public float cursed$angle() { return cursed$a; }
    @Override public float cursed$joint() { return cursed$j; }

    @Inject(method = "compile", at = @At("HEAD"), cancellable = true)
    private void cursed$draw(PoseStack.Pose pose, VertexConsumer to, int light, int overlay, int color, CallbackInfo ci) {
        if (Math.abs(cursed$a) < 0.01F) return;
        Bend.draw(cubes, cursed$a, cursed$j, pose, to, light, overlay, color);
        ci.cancel();
    }

    @Inject(method = "copyFrom", at = @At("TAIL"))
    private void cursed$copy(ModelPart p, CallbackInfo ci) {
        cursed$a = ((Rig.Bendy) (Object) p).cursed$angle();
        cursed$j = ((Rig.Bendy) (Object) p).cursed$joint();
    }
}
