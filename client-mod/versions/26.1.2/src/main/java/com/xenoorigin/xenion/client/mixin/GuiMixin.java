package com.xenoorigin.xenion.client.mixin;

import com.llamalad7.mixinextras.sugar.Local;
import com.xenoorigin.xenion.client.AqualisConfig;
import com.xenoorigin.xenion.client.OnScreen;
import com.xenoorigin.xenion.client.Visuals;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.scores.Objective;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** HUD, custom crosshair and hidden scoreboard. (Since 26.2 the in-game HUD lives in gui.Hud.) */
@Mixin(net.minecraft.client.gui.Gui.class)
public abstract class GuiMixin {
    @Inject(method = "extractRenderState", at = @At("TAIL"))
    private void xenion$renderHud(CallbackInfo ci, @Local(argsOnly = true) GuiGraphicsExtractor graphics) {
        OnScreen.frame(graphics);
    }

    @Inject(method = "extractCrosshair", at = @At("HEAD"), cancellable = true)
    private void aqualis$crosshair(CallbackInfo ci, @Local(argsOnly = true) GuiGraphicsExtractor graphics) {
        if (!AqualisConfig.on("crosshair")) return;
        Visuals.crosshair(graphics);
        ci.cancel();
    }

    @Inject(method = "displayScoreboardSidebar", at = @At("HEAD"), cancellable = true)
    private void aqualis$scoreboard(GuiGraphicsExtractor graphics, Objective objective, CallbackInfo ci) {
        if (AqualisConfig.on("hide_scoreboard")) ci.cancel();
    }
}
