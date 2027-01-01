package com.xenoorigin.xenion.client.mixin;

import com.xenoorigin.xenion.client.MotionBlur;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Motion blur: after the world is drawn, before the hand. (26.1 and 26.2 draw the hand in renderItemInHand, so this runs at its start.) */
@Mixin(GameRenderer.class)
public abstract class GameRendererBlurMixin {
    @Shadow @Final private Camera mainCamera;

    @Inject(method = "renderItemInHand", at = @At("HEAD"))
    private void aqualis$motionBlur(CallbackInfo ci) {
        net.minecraft.util.profiling.Profiler.get().push("aqualis_motion_blur");
        MotionBlur.apply(mainCamera);
        net.minecraft.util.profiling.Profiler.get().pop();
    }
}
