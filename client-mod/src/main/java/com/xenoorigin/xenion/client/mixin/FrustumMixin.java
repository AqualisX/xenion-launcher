package com.xenoorigin.xenion.client.mixin;

import com.xenoorigin.xenion.client.FpsBoost;
import net.minecraft.client.renderer.culling.Frustum;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** FPS boost's "Draw only the middle": what the game thinks you can see gets narrower, so nothing outside it is drawn. */
@Mixin(Frustum.class)
public abstract class FrustumMixin {
    /** The second matrix is the projection. */
    @ModifyVariable(method = "calculateFrustum", at = @At("HEAD"), argsOnly = true, index = 2)
    private Matrix4f aqualis$middle(Matrix4f projection) {
        float part = FpsBoost.focus();
        return part >= 1f ? projection : new Matrix4f(projection).scaleLocal(1f / part, 1f / part, 1f);
    }
}
