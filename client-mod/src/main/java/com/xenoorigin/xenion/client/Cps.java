package com.xenoorigin.xenion.client;

/** Clicks per second for attack (left) and use (right), counted over the last second. */
public final class Cps {
    private static final long[] left = new long[64], right = new long[64];
    private static int li = 0, ri = 0;
    /** When you last attacked, for the crosshair's kick. */
    static volatile long lastLeft;

    private Cps() {}

    public static void left() { lastLeft = System.currentTimeMillis(); left[li++ & 63] = lastLeft; }
    public static void right() { right[ri++ & 63] = System.currentTimeMillis(); }
    public static int leftCps() { return count(left); }
    public static int rightCps() { return count(right); }

    private static int count(long[] a) {
        long since = System.currentTimeMillis() - 1000;
        int n = 0;
        for (long t : a) if (t > since) n++;
        return n;
    }
}
