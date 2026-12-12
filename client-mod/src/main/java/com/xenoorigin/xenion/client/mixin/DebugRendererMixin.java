package com.xenoorigin.xenion.client.mixin;

import com.xenoorigin.xenion.client.World3D;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.debug.DebugRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Hitboxes and the projectile path, drawn in the world with the game's own debug lines. */
@Mixin(DebugRenderer.class)
public abstract class DebugRendererMixin {
    @Inject(method = "emitGizmos", at = @At("TAIL"))
    private void aqualis$lines(Frustum frustum, double x, double y, double z, float partialTick, CallbackInfo ci) {
        World3D.emit(x, y, z, partialTick);
    }
}
