package com.xenoorigin.xenion.client;

import com.xenoorigin.xenion.client.mixin.LoadingOverlayAccessor;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.gui.screens.GenericMessageScreen;
import net.minecraft.client.gui.screens.LevelLoadingScreen;
import net.minecraft.client.gui.screens.LoadingOverlay;
import net.minecraft.client.gui.screens.ProgressScreen;
import net.minecraft.client.gui.screens.Screen;

/**
 * Tells the launcher how far the game's start is, in its log: the launcher keeps its own loading scene
 * over the game until it reads "ready", which is when there is a menu to press or a world to play in.
 */
public final class Loading {
    private static final String TAG = "[Fenix Client] ";
    /** This many ticks in a row must agree before it counts: screens can come and go within a moment. */
    private static final int SURE = 5;
    private static boolean done, joining;
    private static int shown = -1, calm;

    private Loading() {}

    /** The launcher may wait for us from now on. */
    static void start() { System.out.println(TAG + "follow"); }

    /** Every tick, until the first menu or world is there. */
    public static void tick() {
        if (done) return;
        Minecraft mc = Minecraft.getInstance();
        if (Compat.overlay(mc) instanceof LoadingOverlay o) {
            calm = 0;
            // in steps of 5, so the log stays short
            int now = Math.min(100, (int) (((LoadingOverlayAccessor) o).aqualis$progress() * 20f) * 5);
            if (now > shown) { shown = now; System.out.println(TAG + "loading " + now); }
            return;
        }
        Screen s = Compat.screen(mc);
        if (busy(s) || (s == null && mc.player == null)) {
            calm = 0;
            if (!joining && s != null) { joining = true; System.out.println(TAG + "joining"); }
            return;
        }
        if (++calm < SURE) return;
        done = true;
        System.out.println(TAG + "ready");
    }

    /** The first menu or world is there. */
    static boolean done() { return done; }

    /** A screen that only says something is on its way. */
    static boolean busy(Screen s) {
        return s instanceof LevelLoadingScreen || s instanceof ConnectScreen || s instanceof ProgressScreen || s instanceof GenericMessageScreen;
    }
}
