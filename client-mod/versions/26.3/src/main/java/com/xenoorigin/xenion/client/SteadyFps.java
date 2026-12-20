package com.xenoorigin.xenion.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;

/**
 * Steady FPS: when frames drop below the target for a few seconds, shortens the view distance
 * (then entity distance) a step at a time; when there is room again, brings them back up, never past
 * what you had. Your own values are saved first and put back when you turn it off.
 * Only works while you play (not in menus), at most one change every 4 seconds.
 */
public final class SteadyFps {
    private static long lastSample, lastChange;
    private static float avg = -1f;
    private static int below, above;

    private SteadyFps() {}

    public static void tick() {
        long now = System.currentTimeMillis();
        if (now - lastSample < 1000) return;
        lastSample = now;
        Minecraft mc = Minecraft.getInstance();
        if (mc.options == null) return;
        if (!AqualisConfig.on("steady_fps")) { restore(); return; }
        if (mc.level == null || mc.gui.screen() != null) { avg = -1f; below = above = 0; return; }
        Options o = mc.options;
        if (!Tweaks.saved("steady")) {
            Tweaks.save("steady", "render", String.valueOf(o.renderDistance().get()), "entity", String.valueOf(o.entityDistanceScaling().get()));
            lastChange = now;
        }
        int target = Math.max(20, Math.min(120, AqualisConfig.num("steady_target", 45)));
        if (AqualisConfig.on("fps_cap")) target = Math.min(target, AqualisConfig.num("fps_cap_value", 60));
        int fps = mc.getFps();
        avg = avg < 0 ? fps : avg * 0.6f + fps * 0.4f;
        below = avg < target * 0.85f ? below + 1 : 0;
        above = avg >= target * 0.97f ? above + 1 : 0;

        int savedRender = parse(Tweaks.saved("steady", "render", "12"), 12);
        double savedEntity = parseD(Tweaks.saved("steady", "entity", "1.0"), 1.0);
        if (below >= 3 && now - lastChange > 4000) {
            int r = o.renderDistance().get();
            double e = o.entityDistanceScaling().get();
            if (r > 6) o.renderDistance().set(Math.max(6, r - 2));
            else if (e > 0.51) o.entityDistanceScaling().set(Math.max(0.5, e - 0.25));
            else if (r > 4) o.renderDistance().set(r - 1);
            else return;
            change(o, now);
        } else if (above >= 12 && now - lastChange > 8000) {
            int r = o.renderDistance().get();
            double e = o.entityDistanceScaling().get();
            if (e < savedEntity - 0.01) o.entityDistanceScaling().set(Math.min(savedEntity, e + 0.25));
            else if (r < savedRender) o.renderDistance().set(r + 1);
            else return;
            change(o, now);
        }
    }

    private static void change(Options o, long now) {
        lastChange = now; below = 0; above = 0;
        o.save();
        System.out.println("[Aqualis Client] Steady FPS: view " + o.renderDistance().get() + ", entities " + o.entityDistanceScaling().get());
    }

    /** Turned off: put your values back. */
    public static void restore() {
        if (!Tweaks.saved("steady")) return;
        Options o = Minecraft.getInstance().options;
        try {
            o.renderDistance().set(parse(Tweaks.saved("steady", "render", "12"), 12));
            o.entityDistanceScaling().set(parseD(Tweaks.saved("steady", "entity", "1.0"), 1.0));
            o.save();
        } catch (RuntimeException e) {
            System.out.println("[Aqualis Client] couldn't restore view distance: " + e);
        }
        Tweaks.drop("steady");
        avg = -1f; below = above = 0;
    }

    private static int parse(String s, int d) { try { return Integer.parseInt(s); } catch (NumberFormatException e) { return d; } }
    private static double parseD(String s, double d) { try { return Double.parseDouble(s); } catch (NumberFormatException e) { return d; } }
}
