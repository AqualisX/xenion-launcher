package com.xenoorigin.xenion.client;

import com.xenoorigin.xenion.shared.BoostSteps;
import com.xenoorigin.xenion.shared.BoostSteps.Draw;
import com.xenoorigin.xenion.shared.HeapWatch;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;

/**
 * FPS Boost, built into Fenix: lighter graphics (see {@link Tweaks#boost}), and while you play it watches the frame rate and
 * the memory and draws less or more, a step at a time (see {@link BoostSteps}). In a crowd {@link Crowd} draws the players
 * further off plain. The coarser picture is the phone's part: it asks the launcher for it.
 * Your own settings are saved first and come back when it is turned off.
 */
public final class FpsBoost {
    /** Joining a world is slow on its own: wait for it to load before judging. */
    private static final long SETTLE_MS = 15_000;

    private static final BoostSteps steps = new BoostSteps();
    private static final HeapWatch heap = new HeapWatch();
    private static long lastSecond, lastCrowd, joined, phoneTightUntil, told;
    private static int coarse;
    private static Object world;

    private FpsBoost() {}

    public static boolean on() { return AqualisConfig.on("boost"); }

    /** Mobs further off move in fewer steps (see FarPace). */
    public static boolean farCalm() { return on() && !AqualisConfig.str("boost_far", "calm").equals("full"); }

    /** The launcher says the phone itself is running out of memory. */
    static void phoneTight() { phoneTightUntil = System.currentTimeMillis() + 15_000; }

    /** How much of the screen's width and height the world is drawn in (1 = all of it). */
    public static float focus() {
        if (!on() || Minecraft.getInstance().level == null) return 1f;
        int p = AqualisConfig.num("boost_focus", 100);
        return p >= 100 ? 1f : Math.max(40, p) / 100f;
    }

    /** Every frame, from the HUD. */
    public static void tick() {
        long now = System.currentTimeMillis();
        Minecraft mc = Minecraft.getInstance();
        if (mc.options == null) return;
        if (mc.level != world) { world = mc.level; joined = now; steps.pause(); heap.reset(); }
        if (!on()) { Crowd.stop(); picture(0, now); return; }
        if (now - lastCrowd >= 250) { lastCrowd = now; Crowd.look(mc); }
        if (now - lastSecond < 1000) return;
        lastSecond = now;
        if (mc.level == null || Compat.screen(mc) != null) { steps.pause(); return; }
        Options o = mc.options;
        Runtime r = Runtime.getRuntime();
        boolean tight = heap.second(r.totalMemory() - r.freeMemory(), r.maxMemory()) || now < phoneTightUntil;
        if (now - joined < SETTLE_MS && !tight) { steps.pause(); return; }
        Draw is = new Draw(o.renderDistance().get(), o.entityDistanceScaling().get(), coarse);
        Draw to = steps.second(is, own(o), mc.getFps(), target(o), tight, AqualisConfig.str("boost_picture", "off").equals("on"), now);
        if (to != null) {
            if (to.view != is.view) o.renderDistance().set(to.view);
            if (to.things != is.things) o.entityDistanceScaling().set(to.things);
            if (to.view != is.view || to.things != is.things) o.save();
            if (tight) heap.reset();
            System.out.println("[Fenix Client] FPS Boost: " + to + " (" + mc.getFps() + " FPS" + (tight ? ", memory nearly full" : "") + ")");
            picture(to.coarse, now);
        } else picture(coarse, now);
    }

    /** The most it may draw: your own settings, and not past what the boost itself allows. */
    private static Draw own(Options o) {
        int view = num(Tweaks.saved("boost", "render", ""), o.renderDistance().get());
        double things;
        try { things = Double.parseDouble(Tweaks.saved("boost", "entity", "")); } catch (NumberFormatException e) { things = o.entityDistanceScaling().get(); }
        return new Draw(Math.min(view, Tweaks.BOOST_VIEW), Math.min(things, 1.0), 0);
    }

    private static int target(Options o) {
        int t = Math.max(20, Math.min(120, AqualisConfig.num("boost_target", 45)));
        if (AqualisConfig.on("fps_cap")) t = Math.min(t, AqualisConfig.num("fps_cap_value", 60));
        return Math.min(t, o.framerateLimit().get());
    }

    /** Tells the launcher how much coarser to draw: when it changes, and now and then in case it wasn't heard. */
    private static void picture(int to, long now) {
        if (to == coarse && (coarse == 0 || now - told < 10_000)) return;
        coarse = to; told = now;
        FpsMeter.send("pic " + AqualisConfig.token + " " + to);
    }

    private static int num(String s, int d) { try { return Integer.parseInt(s); } catch (NumberFormatException e) { return d; } }
}
