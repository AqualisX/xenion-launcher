package com.xenoorigin.xenion.client.mixin;

import com.xenoorigin.xenion.client.Compat;
import com.mojang.blaze3d.platform.FramerateLimitTracker;
import com.xenoorigin.xenion.client.AqualisConfig;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Dynamic FPS: draws fewer frames while a menu is open or the game is paused, to save battery and heat. */
@Mixin(FramerateLimitTracker.class)
public abstract class FramerateLimitTrackerMixin {
    @Inject(method = "getFramerateLimit", at = @At("RETURN"), cancellable = true)
    private void aqualis$dynamic(CallbackInfoReturnable<Integer> cir) {
        if (!AqualisConfig.on("dynamic_fps")) return;
        Minecraft mc = Minecraft.getInstance();
        int cap;
        if (!mc.isWindowActive()) cap = 10;
        else if (mc.isPaused()) cap = 15;
        else if (Compat.screen(mc) != null && mc.level != null) cap = 30;
        else return;
        cir.setReturnValue(Math.min(cir.getReturnValueI(), cap));
    }
}
