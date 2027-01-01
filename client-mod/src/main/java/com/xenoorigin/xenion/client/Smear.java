package com.xenoorigin.xenion.client;

/**
 * How far and which way the motion blur smears, the same on every game version.
 * It follows the speed of the turn, evened out over a few frames: a finger sends its moves unevenly, and a smear
 * measured from one frame alone jumps between long and none. The "shutter" is a fixed time, so the smear
 * doesn't get longer when the game gets slower.
 */
public final class Smear {
    private Smear() {}

    /** How quickly the smear follows the turn, in seconds. Short, so nothing is left behind when you stop. */
    static final float FOLLOW = 0.025f;
    /** The longest smear, as a part of the screen. */
    static final float MAX = 0.06f;
    /** Shorter than this can't be seen, so nothing is drawn. */
    static final float MIN = 0.002f;
    /** From this length on the smear has its full strength; up to here it comes in softly. */
    static final float FULL = 0.012f;
    /** Below this many FPS the blur turns itself off; it comes back at [ON_FPS] and not sooner than [HOLD_MS]. */
    static final int OFF_FPS = 30, ON_FPS = 36;
    static final long HOLD_MS = 10_000;

    private static float lastYaw, lastPitch, yawSpeed, pitchSpeed; // degrees, degrees a second
    private static long lastAt;
    private static boolean slow;
    private static long slowSince;

    /** Each frame, also while the blur is off. Direction and length in parts of the screen, and how strong; null: nothing to draw. */
    static float[] next(float yaw, float pitch, float fovY, float aspect, float shutter) {
        long now = System.nanoTime();
        float dt = (now - lastAt) / 1e9f, dYaw = wrap(yaw - lastYaw), dPitch = pitch - lastPitch;
        boolean cut = lastAt == 0 || dt > 0.25f || Math.abs(dYaw) > 100f; // the first frame, a pause, a teleport
        lastAt = now; lastYaw = yaw; lastPitch = pitch;
        if (cut) { yawSpeed = pitchSpeed = 0; return null; }
        yawSpeed = follow(yawSpeed, dYaw, dt); pitchSpeed = follow(pitchSpeed, dPitch, dt);
        return of(yawSpeed, pitchSpeed, fovY, aspect, shutter);
    }

    static float follow(float speed, float moved, float dt) {
        dt = Math.max(dt, 0.001f);
        return speed + (moved / dt - speed) * (1f - (float) Math.exp(-dt / FOLLOW));
    }

    /** The smear of a turn at this many degrees a second; null when it is too small to see. */
    public static float[] of(float yawSpeed, float pitchSpeed, float fovYDeg, float aspect, float shutter) {
        double fovY = Math.toRadians(Math.max(10, fovYDeg));
        double fovX = 2 * Math.atan(Math.tan(fovY / 2) * aspect);
        float x = (float) (Math.toRadians(yawSpeed * shutter) / fovX), y = (float) (Math.toRadians(pitchSpeed * shutter) / fovY);
        float len = (float) Math.hypot(x, y);
        if (len < MIN) return null;
        float t = Math.min(1f, (len - MIN) / (FULL - MIN));
        if (len > MAX) { x *= MAX / len; y *= MAX / len; }
        return new float[] { -x, y, 0.85f * t * t * (3f - 2f * t) };
    }

    /** How long the "shutter" stays open, in seconds. */
    static float shutter() {
        switch (AqualisConfig.str("motion_blur_strength", "medium")) {
            case "low": return 0.006f;
            case "high": return 0.015f;
            default: return 0.010f;
        }
    }

    /** Whether to leave the blur out because the game is slow: there the frames matter more than the smear. */
    static boolean tooSlow(int fps) {
        long now = System.currentTimeMillis();
        boolean was = slow;
        slow = was ? now - slowSince < HOLD_MS || fps < ON_FPS : fps < OFF_FPS;
        if (slow && !was) slowSince = now;
        return slow;
    }

    /** The smear is made on a picture this many times smaller (about 360 lines high), so a big screen costs no more than a small one. */
    static int shrink(int height) { return Math.max(2, Math.min(4, Math.round(height / 360f))); }

    static float wrap(float deg) {
        deg %= 360f;
        if (deg > 180f) deg -= 360f;
        if (deg < -180f) deg += 360f;
        return deg;
    }
}
