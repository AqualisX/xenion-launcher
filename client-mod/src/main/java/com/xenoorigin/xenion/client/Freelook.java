package com.xenoorigin.xenion.client;

import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;

/**
 * Freelook: while held, the camera orbits the player in third person and the player keeps facing
 * the same way. Let go and the view snaps back to where it was.
 */
public final class Freelook {
    public static volatile boolean active;
    public static float yaw, pitch;
    private static CameraType before;

    private Freelook() {}

    public static void press() {
        Minecraft mc = Minecraft.getInstance();
        if (active || mc.player == null) return;
        Arrival.end();
        yaw = mc.player.getYRot();
        pitch = mc.player.getXRot();
        before = mc.options.getCameraType();
        if (before.isFirstPerson()) mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
        active = true;
    }

    public static void release() {
        if (!active) return;
        active = false;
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
