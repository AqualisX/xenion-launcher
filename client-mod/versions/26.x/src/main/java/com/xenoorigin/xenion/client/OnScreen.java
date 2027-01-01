package com.xenoorigin.xenion.client;

import net.minecraft.client.gui.GuiGraphicsExtractor;

/** Everything Fenix does once a frame on top of the game's own HUD. Called by GuiMixin, which hooks a different class in each version. */
public final class OnScreen {
    private OnScreen() {}

    public static void frame(GuiGraphicsExtractor graphics) {
        // each part under its own name in Minecraft's profiler (F3+L), so a recording shows what Fenix costs;
        // the profiler does nothing unless a recording runs
        net.minecraft.util.profiling.ProfilerFiller p = net.minecraft.util.profiling.Profiler.get();
        p.push("aqualis");
        p.push("fps_meter"); FpsMeter.tick();
        p.popPush("badges"); Badges.tick();
        p.popPush("friends"); FriendToast.tick();
        p.popPush("emotes"); Emotes.tick();
        p.popPush("steady_fps"); SteadyFps.tick();
        p.popPush("kill_fx"); KillFx.tick();
        p.popPush("combat"); Combat.tick();
        p.popPush("music"); Music.frame();
        p.popPush("aura"); Aura.tick();
        p.popPush("replay"); Replay.tick();
        p.popPush("low_hp"); LowHp.render(graphics);
        p.popPush("sword_trail"); SwordTrail.render(graphics);
        p.popPush("waypoints"); WaypointHud.render(graphics);
        p.popPush("hud"); Hud.render(graphics);
        p.popPush("kill_hud"); KillFx.renderHud(graphics);
        p.popPush("friend_toast"); FriendToast.render(graphics);
        p.pop();
        p.pop();
    }
}
