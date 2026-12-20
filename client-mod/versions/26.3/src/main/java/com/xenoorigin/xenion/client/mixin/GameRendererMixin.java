package com.xenoorigin.xenion.client.mixin;

import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** 26.3: zoom moved to CameraMixin (the camera owns the field of view now). */
@Mixin(GameRenderer.class)
public abstract class GameRendererMixin {
    /** Development FPS bench: marks each frame (does nothing unless a demo script runs a bench). */
    @Inject(method = "render", at = @At("HEAD"))
    private void aqualis$benchFrame(CallbackInfo ci) { com.xenoorigin.xenion.client.Demo.frame(); }
}
