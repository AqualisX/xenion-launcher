package com.xenoorigin.xenion.client;

import java.util.HashMap;
import java.util.Map;

/**
 * Movement for everything Fenix draws while you play: values that glide to where they should be and
 * numbers whose digits roll over. Speeds don't depend on the frame rate. With "Reduce motion" on in
 * the app everything jumps straight to its place. Render thread only.
 */
final class Anim {
    private Anim() {}

    private static final Map<String, float[]> values = new HashMap<>();
    private static final Map<String, Roll> rolls = new HashMap<>();
    private static long lastNs;
    /** Seconds since the last frame, at most a tenth. */
    static float dt = 0.016f;

    static boolean still() { return AqualisConfig.on("ui_still"); }

    /** Once per frame, before anything is drawn. */
    static void frame() {
        long now = System.nanoTime();
        dt = lastNs == 0 ? 0.016f : Math.min(0.1f, (now - lastNs) / 1e9f);
        lastNs = now;
    }

    /** One step of {@code v} toward {@code target}; higher speed gets there sooner. */
    static float step(float v, float target, float speed) {
        if (still()) return target;
        float n = v + (target - v) * (1f - (float) Math.exp(-dt * speed));
        return Math.abs(target - n) < 0.002f ? target : n;
    }

    /** A named value gliding to {@code target}; the first time it is there at once. Call once per frame. */
    static float to(String key, float target, float speed) {
        float[] v = values.get(key);
        if (v == null) { values.put(key, new float[]{target}); return target; }
        return v[0] = step(v[0], target, speed);
    }

    /** Forgets everything (you left the world). */
    static void clear() { values.clear(); rolls.clear(); }

    static float clamp(float t) { return Math.max(0f, Math.min(1f, t)); }

    static float easeOut(float t) { float u = 1f - clamp(t); return 1f - u * u * u; }

    /** 0 to 1 with a small bounce past the end; {@code t} in seconds. */
    static float spring(float t) {
        if (t <= 0f) return 0f;
        if (t >= 0.45f || still()) return 1f;
        float x = t / 0.45f;
        return 1f - (float) (Math.exp(-6 * x) * Math.cos(10 * x)) * (1f - x * x * x);
    }

    static int color(float a, int argb) {
        int al = Math.max(0, Math.min(255, Math.round(((argb >>> 24) & 0xFF) * a)));
        return (al << 24) | (argb & 0xFFFFFF);
    }

    /** How a value's text moves from one state to the next: digit by digit, or the whole text when it has words. */
    static final class Roll {
        static final float TIME = 0.2f;
        private static final int MAX = 24;
        String now, before = "";
        boolean whole;
        /** 1 when the value went up (digits come from below), -1 when it went down. */
        int dir = 1;
        private long at;
        /** Counted from the right, so the ones stay the ones when a digit is added. */
        private final char[] old = new char[MAX];
        private final long[] since = new long[MAX];

        void set(String s, long ms) {
            if (s.equals(now)) return;
            if (now == null || still()) { now = s; at = 0; whole = false; java.util.Arrays.fill(since, 0); return; }
            // values that change all the time (walking coordinates) just change; rolling would only blur them
            boolean calm = ms - at > 280;
            whole = hasLetter(s) || hasLetter(now) || s.length() > MAX;
            dir = s.length() != now.length() ? (s.length() > now.length() ? 1 : -1) : (s.compareTo(now) > 0 ? 1 : -1);
            if (s.startsWith("-") && now.startsWith("-")) dir = -dir;
            for (int i = 0; i < MAX; i++) {
                char a = fromRight(now, i), b = fromRight(s, i);
                if (a != b) { old[i] = a; since[i] = calm ? ms : 0; }
            }
            before = now;
            now = s;
            at = ms;
        }

        private static char fromRight(String s, int i) { return i < s.length() ? s.charAt(s.length() - 1 - i) : 0; }

        private static boolean hasLetter(String s) {
            for (int i = 0; i < s.length(); i++) if (Character.isLetter(s.charAt(i))) return true;
            return false;
        }

        /** 0 (just changed) to 1 (settled) for the whole text. */
        float progress(long ms) { return at == 0 ? 1f : clamp((ms - at) / 1000f / TIME); }

        /** The same for one character, counted from the right. */
        float progress(int right, long ms) { return right >= MAX || since[right] == 0 ? 1f : clamp((ms - since[right]) / 1000f / TIME); }

        char old(int right) { return right < MAX ? old[right] : 0; }
    }

    static Roll roll(String key, String value, long ms) {
        Roll r = rolls.get(key);
        if (r == null) rolls.put(key, r = new Roll());
        r.set(value, ms);
        return r;
    }
}
