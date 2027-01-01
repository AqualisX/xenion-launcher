package com.xenoorigin.xenion.client;

import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;

/**
 * Freelook: while held, the camera orbits the player in third person and the player keeps facing
 * the same way. Let go and the view swings back to where it was.
 */
public final class Freelook {
    public static volatile boolean active;
    public static float yaw, pitch;
    private static CameraType before;

    private Freelook() {}

    /** The button is let go and the view is on its way back. */
    private static boolean returning;

    /** Whether looking around turns the view (not while it swings back). */
    public static boolean holding() { return active && !returning; }

    public static void press() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;
        if (active) { returning = false; return; }
        Arrival.end();
        yaw = mc.player.getYRot();
        pitch = mc.player.getXRot();
        before = mc.options.getCameraType();
        if (before.isFirstPerson()) mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
        active = true;
        returning = false;
    }

    /** The button was let go: the view swings back behind you, then your own camera returns. */
    public static void letGo() {
        if (!active) return;
        if (Anim.still()) release(); else returning = true;
    }

    /** Every frame. */
    static void frame() {
        if (!returning) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) { release(); return; }
        float k = 1f - (float) Math.exp(-Anim.dt * 18f);
        float dy = net.minecraft.util.Mth.wrapDegrees(mc.player.getYRot() - yaw), dp = mc.player.getXRot() - pitch;
        yaw += dy * k;
        pitch += dp * k;
        if (Math.abs(dy) < 1.5f && Math.abs(dp) < 1.5f) release();
    }

    public static void release() {
        if (!active) return;
        active = false;
        returning = false;
        Minecraft mc = Minecraft.getInstance();
        if (before != null) mc.options.setCameraType(before);
        before = null;
    }

    /** Mouse / touch look while active. Same maths as Entity.turn. */
    public static void turn(double dx, double dy) {
        yaw += (float) dx * 0.15f;
        pitch = Math.max(-90f, Math.min(90f, pitch + (float) dy * 0.15f));
    }
}
