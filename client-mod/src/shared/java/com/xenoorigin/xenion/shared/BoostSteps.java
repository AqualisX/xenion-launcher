package com.xenoorigin.xenion.shared;

/**
 * FPS Boost's judgement: once a second it is told how the game runs and answers with what to draw next, one step at a time.
 * Too slow: shorter view distance, then fewer things in the distance, then a shorter view again, then (only if allowed) a
 * coarser picture. Fast for a while: back up the same way, never past the player's own values. A step up that turns out too
 * much is taken back, and the next try waits longer, so the world doesn't keep loading and unloading.
 */
public final class BoostSteps {
    /** Chunks drawn: what it goes down to first, and the least. */
    public static final int SOFT_VIEW = 6, MIN_VIEW = 4;
    public static final double MIN_THINGS = 0.5;
    /** How many steps the picture can get coarser. */
    public static final int MAX_COARSE = 3;

    private static final int SLOW_SECONDS = 3, FAST_SECONDS = 12;
    private static final long REST_MS = 4_000, UP_MS = 8_000, UP_MAX_MS = 120_000, FAILED_MS = 20_000, TIGHT_MS = 60_000;

    /** What is drawn: chunks, how far things are drawn (the game's entity distance), and how many steps coarser the picture is. */
    public static final class Draw {
        public final int view; public final double things; public final int coarse;
        public Draw(int view, double things, int coarse) { this.view = view; this.things = things; this.coarse = coarse; }
        @Override public boolean equals(Object o) { return o instanceof Draw d && d.view == view && Math.abs(d.things - things) < 0.01 && d.coarse == coarse; }
        @Override public int hashCode() { return view * 31 + coarse; }
        @Override public String toString() { return "view " + view + ", things " + things + ", coarse " + coarse; }
    }

    private float average = -1;
    private int slow, fast;
    private long changed, raised, tightAt = Long.MIN_VALUE / 2, upWait = UP_MS;

    /** Forget the frame rate so far (a menu was open, the game was paused). */
    public void pause() { average = -1; slow = fast = 0; }

    /**
     * @param now what is drawn, {@code own} what the player picked
     * @param target frames per second to hold; {@code tight} when memory is nearly full
     * @return what to draw from now on, or null to leave it
     */
    public Draw second(Draw now, Draw own, int fps, int target, boolean tight, boolean mayCoarsen, long ms) {
        average = average < 0 ? fps : average * 0.6f + fps * 0.4f;
        slow = average < target * 0.85f ? slow + 1 : 0;
        fast = average >= target * 0.97f ? fast + 1 : 0;
        if (tight) tightAt = ms;
        if (ms - changed < REST_MS) return null;
        // chunks are most of what fills the memory, so that is what goes
        if (tight && now.view > MIN_VIEW) return step(new Draw(Math.max(MIN_VIEW, now.view - 2), now.things, now.coarse), ms);
        if (!mayCoarsen && now.coarse > 0) return step(new Draw(now.view, now.things, 0), ms);
        if (slow >= SLOW_SECONDS) {
            Draw d = down(now, mayCoarsen);
            if (d == null) return null;
            upWait = raised != 0 && ms - raised < FAILED_MS ? Math.min(UP_MAX_MS, upWait * 2) : upWait;
            raised = 0;
            return step(d, ms);
        }
        if (fast >= FAST_SECONDS && ms - changed >= upWait && ms - tightAt > TIGHT_MS) {
            Draw d = up(now, own);
            if (d == null) return null;
            if (raised != 0) upWait = UP_MS; // the last step up held
            raised = ms;
            return step(d, ms);
        }
        return null;
    }

    private Draw step(Draw d, long ms) { changed = ms; slow = fast = 0; return d; }

    private static Draw down(Draw n, boolean mayCoarsen) {
        if (n.view > SOFT_VIEW) return new Draw(Math.max(SOFT_VIEW, n.view - 2), n.things, n.coarse);
        if (n.things > MIN_THINGS + 0.01) return new Draw(n.view, Math.max(MIN_THINGS, n.things - 0.25), n.coarse);
        if (n.view > MIN_VIEW) return new Draw(n.view - 1, n.things, n.coarse);
        return mayCoarsen && n.coarse < MAX_COARSE ? new Draw(n.view, n.things, n.coarse + 1) : null;
    }

    private static Draw up(Draw n, Draw own) {
        if (n.coarse > 0) return new Draw(n.view, n.things, n.coarse - 1);
        if (n.view < Math.min(SOFT_VIEW, own.view)) return new Draw(n.view + 1, n.things, 0);
        if (n.things < own.things - 0.01) return new Draw(n.view, Math.min(own.things, n.things + 0.25), 0);
        return n.view < own.view ? new Draw(n.view + 1, n.things, 0) : null;
    }
}
