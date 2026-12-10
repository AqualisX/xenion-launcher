package com.xenoorigin.xenion.client;

/** Zoom: while held, the field of view eases down to a quarter; it eases back when let go. */
public final class Zoom {
    public static volatile boolean held;
    private static float current = 1f;
    private static long lastNs = 0;

    private Zoom() {}

    /** Multiplier for the field of view, called once per rendered frame. */
    public static float factor() {
        long now = System.nanoTime();
        float dt = lastNs == 0 ? 0f : Math.min(0.1f, (now - lastNs) / 1e9f);
        lastNs = now;
        float target = held && AqualisConfig.zoom ? 0.25f : 1f;
        current += (target - current) * Math.min(1f, dt * 12f);
        if (Math.abs(target - current) < 0.002f) current = target;
        return current;
    }
}
