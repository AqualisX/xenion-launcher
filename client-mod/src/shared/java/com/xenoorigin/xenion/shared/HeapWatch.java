package com.xenoorigin.xenion.shared;

/**
 * Tells when the game's own memory is nearly full of things it still needs. What is in use goes up and drops at every clean-up,
 * so only the lowest point of the last while counts: if even that is close to the top, there is no room left.
 */
public final class HeapWatch {
    private static final int SECONDS = 12;
    private static final double FULL = 0.90;
    private final double[] used = new double[SECONDS];
    private int count;

    /** Once a second: megabytes (or bytes) in use and the most there can be. */
    public boolean second(double inUse, double most) {
        used[count++ % SECONDS] = most <= 0 ? 0 : inUse / most;
        if (count < SECONDS) return false;
        double low = 1;
        for (double u : used) low = Math.min(low, u);
        return low > FULL;
    }

    public void reset() { count = 0; }
}
