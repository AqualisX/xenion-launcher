package com.xenoorigin.xenion.client.mixin;

import com.llamalad7.mixinextras.sugar.Local;
import com.xenoorigin.xenion.client.AqualisConfig;
import com.xenoorigin.xenion.client.FpsMeter;
import com.xenoorigin.xenion.client.Hud;
import com.xenoorigin.xenion.client.Visuals;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.scores.Objective;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** HUD, custom crosshair and hidden scoreboard. 26.3: the in-game HUD lives in gui.Hud now. */
@Mixin(net.minecraft.client.gui.Hud.class)
public abstract class GuiMixin {
    @Inject(method = "extractRenderState", at = @At("TAIL"))
    private void xenion$renderHud(CallbackInfo ci, @Local(argsOnly = true) GuiGraphicsExtractor graphics) {
        // each part under its own name in Minecraft's profiler (F3+L), so a recording shows what Fenix costs;
        // the profiler does nothing unless a recording runs
        net.minecraft.util.profiling.ProfilerFiller p = net.minecraft.util.profiling.Profiler.get();
        p.push("aqualis");
        p.push("fps_meter"); FpsMeter.tick();
        p.popPush("badges"); com.xenoorigin.xenion.client.Badges.tick();
        p.popPush("friends"); com.xenoorigin.xenion.client.FriendToast.tick();
        p.popPush("emotes"); com.xenoorigin.xenion.client.Emotes.tick();
        p.popPush("steady_fps"); com.xenoorigin.xenion.client.SteadyFps.tick();
        p.popPush("kill_fx"); com.xenoorigin.xenion.client.KillFx.tick();
        p.popPush("combat"); com.xenoorigin.xenion.client.Combat.tick();
        p.popPush("music"); com.xenoorigin.xenion.client.Music.frame();
        p.popPush("aura"); com.xenoorigin.xenion.client.Aura.tick();
        p.popPush("replay"); com.xenoorigin.xenion.client.Replay.tick();
        p.popPush("low_hp"); com.xenoorigin.xenion.client.LowHp.render(graphics);
        p.popPush("sword_trail"); com.xenoorigin.xenion.client.SwordTrail.render(graphics);
        p.popPush("waypoints"); com.xenoorigin.xenion.client.Waypoints.render(graphics);
        p.popPush("hud"); Hud.render(graphics);
        p.popPush("kill_hud"); com.xenoorigin.xenion.client.KillFx.renderHud(graphics);
        p.popPush("friend_toast"); com.xenoorigin.xenion.client.FriendToast.render(graphics);
        p.pop();
        p.pop();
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
