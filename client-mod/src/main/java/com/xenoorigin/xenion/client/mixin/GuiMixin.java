package com.xenoorigin.xenion.client.mixin;

import com.xenoorigin.xenion.client.AqualisConfig;
import com.xenoorigin.xenion.client.FpsMeter;
import com.xenoorigin.xenion.client.Hud;
import com.xenoorigin.xenion.client.Visuals;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.scores.Objective;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** HUD, custom crosshair and hidden scoreboard. */
@Mixin(Gui.class)
public abstract class GuiMixin {
    @Inject(method = "render", at = @At("TAIL"))
    private void xenion$renderHud(GuiGraphics graphics, DeltaTracker delta, CallbackInfo ci) {
        FpsMeter.tick();
        com.xenoorigin.xenion.client.Badges.tick();
        com.xenoorigin.xenion.client.Emotes.tick();
        com.xenoorigin.xenion.client.SteadyFps.tick();
        com.xenoorigin.xenion.client.KillFx.tick();
        com.xenoorigin.xenion.client.Combat.tick();
        com.xenoorigin.xenion.client.Music.frame();
        com.xenoorigin.xenion.client.Aura.tick();
        com.xenoorigin.xenion.client.Replay.tick();
        com.xenoorigin.xenion.client.LowHp.render(graphics);
        com.xenoorigin.xenion.client.SwordTrail.render(graphics);
        com.xenoorigin.xenion.client.Waypoints.render(graphics);
        Hud.render(graphics);
        com.xenoorigin.xenion.client.KillFx.renderHud(graphics);
    }

    @Inject(method = "renderCrosshair", at = @At("HEAD"), cancellable = true)
    private void aqualis$crosshair(GuiGraphics graphics, DeltaTracker delta, CallbackInfo ci) {
        if (!AqualisConfig.on("crosshair")) return;
        Visuals.crosshair(graphics);
        ci.cancel();
    }

    @Inject(method = "displayScoreboardSidebar", at = @At("HEAD"), cancellable = true)
    private void aqualis$scoreboard(GuiGraphics graphics, Objective objective, CallbackInfo ci) {
        if (AqualisConfig.on("hide_scoreboard")) ci.cancel();
    }
}
