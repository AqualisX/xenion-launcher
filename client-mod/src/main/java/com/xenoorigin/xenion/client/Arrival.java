package com.xenoorigin.xenion.client;

import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.minecraft.client.player.LocalPlayer;

/**
 * When you come into a world the camera first circles you, from up in the air down to your own eyes. It
 * flies only where there is room, so it never looks through a wall. Moving, looking around or pressing
 * anything takes you straight into the game. Only the picture moves: the game itself knows nothing of it.
 */
public final class Arrival {
    /** How long the flight takes, and what is left of it once you touch something (seconds). */
    private static final double FLY = 5.6, HURRY = 0.45;
    /** The launcher's loading scene is still leaving the screen this long after the world is there. */
    private static final double CURTAIN = 0.75;
    private static final float FAR = 20f, HIGH = 30f, ROUND = 230f;
    /** Closer than this the player isn't drawn: the camera is about to be in their head. */
    private static final float INSIDE = 0.75f;

    /** Where the camera wants to be: its angles, and how far back from the eyes. */
    public record Shot(float yaw, float pitch, float back) {
        public boolean outside() { return back > INSIDE; }
    }

    /** Asks the game how far back the camera can go from the eyes at these angles, up to {@code want}. */
    public interface Room { float back(float yaw, float pitch, float want); }

    private static Object met;
    private static boolean active, hurry, hudWasShown;
    private static CameraType before;
    private static float yaw, pitch, end;
    private static double at, wait, pace;
    private static long last;
    private static float[] room;

    private Arrival() {}

    /** Each frame, from the camera: where it goes now, or null when it is the player's own. */
    public static Shot frame(Room rays) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer p = mc.player;
        if (p == null || mc.getConnection() == null) return null;
        long now = System.nanoTime();
        if (!active) {
            Object here = mc.getConnection().getConnection();
            // the game's loading screen still covers the world
            if (here == met || Loading.busy(Compat.screen(mc)) || Compat.overlay(mc) != null) return null;
            met = here;
            if (!AqualisConfig.on("arrival") || AqualisConfig.on("ui_still") || Compat.screen(mc) != null) return null;
            if (mc.getCameraEntity() != p || p.isSpectator() || p.isSleeping() || p.isDeadOrDying()) return null;
            begin(mc, p, rays, now);
        }
        double dt = Math.min(0.2, (now - last) / 1e9);
        last = now;
        if (Loading.done()) { if (wait > 0) wait -= dt; else at += dt * pace; }
        double u = at / FLY;
        if (u >= 0.995) { end(); return null; }
        return shot(u);
    }

    private static void begin(Minecraft mc, LocalPlayer p, Room rays, long now) {
        Freelook.release();
        before = mc.options.getCameraType();
        end = before.isFirstPerson() ? 0f : 4f;
        yaw = p.getYRot(); pitch = p.getXRot();
        at = 0; pace = 1; hurry = false; last = now;
        wait = Loading.done() ? 0 : CURTAIN;
        // how much room there is along the way, smoothed, so the camera glides past a tree instead of jumping
        int n = 56, wide = 5;
        float[] free = new float[n];
        for (int i = 0; i < n; i++) { Shot s = path(i / (n - 1.0)); free[i] = rays.back(s.yaw, s.pitch, s.back); }
        float[] low = new float[n];
        for (int i = 0; i < n; i++) { float m = FAR; for (int k = Math.max(0, i - wide); k <= Math.min(n - 1, i + wide); k++) m = Math.min(m, free[k] / Math.max(0.01f, path(k / (n - 1.0)).back)); low[i] = m; }
        room = new float[n];
        for (int i = 0; i < n; i++) { float sum = 0; int c = 0; for (int k = Math.max(0, i - wide); k <= Math.min(n - 1, i + wide); k++) { sum += low[k]; c++; } room[i] = sum / c; }
        if (before.isFirstPerson()) mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
        hudWasShown = Compat.hud(mc, false);
        active = true;
    }

    /** The flight with all the room in the world, {@code u} of the way through. */
    private static Shot path(double u) {
        // already moving when you first see it, and settling softly at the end
        float turn = (float) (1 - Math.pow(1 - Math.min(1, u / 0.92), 2)), near = (float) (0.3 * u + 0.7 * smooth(u));
        float back = end + (FAR - end) * (float) Math.pow(1 - near, 1.25);
        return new Shot(yaw + ROUND * (1 - turn), pitch + (HIGH - pitch) * (float) Math.pow(1 - near, 0.9), back);
    }

    private static Shot shot(double u) {
        Shot s = path(u);
        float x = (float) Math.min(room.length - 1.001, Math.max(0, u * (room.length - 1)));
        int i = (int) x;
        return new Shot(s.yaw, s.pitch, s.back * (room[i] + (room[i + 1] - room[i]) * (x - i)));
    }

    private static double smooth(double x) { x = Math.max(0, Math.min(1, x)); return x * x * (3 - 2 * x); }

    /** Every tick: anything the player does, or that happens to them, brings the camera home. */
    public static void tick() {
        if (!active) return;
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer p = mc.player;
        if (p == null || Compat.screen(mc) != null || mc.getCameraEntity() != p || p.isDeadOrDying()) { end(); return; }
        Options o = mc.options;
        if (o.keyUp.isDown() || o.keyDown.isDown() || o.keyLeft.isDown() || o.keyRight.isDown() || o.keyJump.isDown() || o.keyShift.isDown()
            || o.keyAttack.isDown() || o.keyUse.isDown() || p.hurtTime > 0 || Math.abs(p.getYRot() - yaw) + Math.abs(p.getXRot() - pitch) > 2f) {
            if (!hurry) pace = Math.max(1, (FLY - at) / HURRY);
            hurry = true; wait = 0;
        }
    }

    /** Hands the camera back. */
    public static void end() {
        if (!active) return;
        active = false;
        Minecraft mc = Minecraft.getInstance();
        if (before != null && mc.options.getCameraType() == CameraType.THIRD_PERSON_BACK) mc.options.setCameraType(before);
        if (hudWasShown) Compat.hud(mc, true);
    }
}
