package com.xenoorigin.xenion.shared;

/**
 * How often a mob's pose is worked out anew: close by on every frame, further off a few times a second. It is still drawn, and
 * moved, on every frame.
 */
public final class FarPace {
    /** Blocks: nearer than this every frame; from here 15 times a second; from FAR on 8 times. */
    public static final int NEAR = 16, FAR = 32;
    private static final int MID_MS = 66, FAR_MS = 125;

    private FarPace() {}

    /** Is it time again for mob {@code id}, last done at {@code last}? Each has its own moment, so they don't all come in the same frame. */
    public static boolean due(int id, double distanceSq, long last, long now) {
        if (distanceSq < NEAR * NEAR) return true;
        int every = distanceSq < FAR * FAR ? MID_MS : FAR_MS;
        long own = Math.floorMod(id * 31L, every);
        return now < last || now - last >= every || Math.floorDiv(now + own, every) != Math.floorDiv(last + own, every);
    }
}
