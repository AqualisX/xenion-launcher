package com.xenoorigin.xenion.client;

/** Zoom: while held, the field of view eases down by the chosen level; it eases back when let go. */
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
        float level = Math.max(2, Math.min(10, AqualisConfig.num("zoom_level", 4)));
        float target = held && AqualisConfig.on("zoom") ? 1f / level : 1f;
        current = Anim.still() ? target : current + (target - current) * (1f - (float) Math.exp(-dt * 13f));
        if (Math.abs(target - current) < 0.002f) current = target;
        return current;
    }
}
