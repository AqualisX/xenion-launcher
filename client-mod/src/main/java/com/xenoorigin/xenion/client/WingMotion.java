package com.xenoorigin.xenion.client;

/**
 * How the vampire wings move with the player, the same as the launcher's WingMotion.kt. Each frame
 * step() eases the wings toward what the player is doing and sweep()/lift() say where each wing is:
 * resting beats slowly, walking bobs with the steps, sprinting sweeps back, sneaking and swimming
 * fold tight; flying beats hard (harder going up, still gliding down), an elytra spreads them wide,
 * falling flutters; a jump, a landing or a hit gives one big flap; turning makes them trail.
 * Angles are the launcher's degrees: sweep = how far back, lift = how far the tips are raised.
 */
public final class WingMotion {
    private WingMotion() {}

    public enum Mode { REST, WALK, SPRINT, SNEAK, SWIM, FALL, HOVER, FLY_UP, FLY_DOWN, FLY_FAST, GLIDE }

    /** sweep, lift, sweep swing, lift swing, beats (radians a second) */
    static float[] target(Mode m) {
        return switch (m) {
            case REST -> new float[]{22f, 0f, 6f, 6f, 2.2f};
            case WALK -> new float[]{28f, -4f, 3f, 3f, 2.2f};
            case SPRINT -> new float[]{46f, -20f, 2f, 2f, 3f};
            case SNEAK -> new float[]{50f, -28f, 1f, 1f, 1.5f};
            case SWIM -> new float[]{60f, -32f, 2f, 2f, 1.2f};
            case FALL -> new float[]{8f, 14f, 4f, 6f, 9f};
            case HOVER -> new float[]{12f, 6f, 8f, 30f, 6f};
            case FLY_UP -> new float[]{10f, 8f, 8f, 38f, 8f};
            case FLY_DOWN -> new float[]{6f, 16f, 2f, 4f, 3f};
            case FLY_FAST -> new float[]{20f, 4f, 6f, 22f, 6f};
            case GLIDE -> new float[]{4f, 10f, 1f, 3f, 2f};
        };
    }

    public static Mode mode(boolean flying, boolean gliding, boolean onGround, float dy, float speed,
                            boolean sprinting, boolean sneaking, boolean swimming, float walkAmount) {
        if (swimming) return Mode.SWIM;
        if (gliding) return Mode.GLIDE;
        if (flying && dy > 0.05f) return Mode.FLY_UP;
        if (flying && dy < -0.05f) return Mode.FLY_DOWN;
        if (flying && speed > 0.3f) return Mode.FLY_FAST;
        if (flying) return Mode.HOVER;
        if (!onGround && dy < -0.35f) return Mode.FALL;
        if (sneaking) return Mode.SNEAK;
        if (sprinting) return Mode.SPRINT;
        if (walkAmount > 0.1f) return Mode.WALK;
        return Mode.REST;
    }

    public static final class State {
        float sweep = 22f, lift = 0f, swingSweep = 6f, swingLift = 6f, beat = 2.2f;
        double phase = 0;
        float kick = 0f, flare = 0f, turn = 0f, lastYaw = Float.NaN;
        boolean wasGround = true;
        float air = 0f, walkPos = 0f, walkAmount = 0f;
        Mode mode = Mode.REST;
        public Mode mode() { return mode; }
    }

    /** Moves the wings on by dt seconds. dy and speed are blocks a tick; yaw is the body's turn in degrees. */
    public static void step(State s, boolean flying, boolean gliding, boolean onGround, float dy, float speed, boolean sprinting,
                            boolean sneaking, boolean swimming, float walkPos, float walkAmount, float yaw, boolean hurt, float dt) {
        float d = Math.max(0f, Math.min(0.1f, dt));
        Mode mode = mode(flying, gliding, onGround, dy, speed, sprinting, sneaking, swimming, walkAmount);
        s.mode = mode;
        float[] t = target(mode);
        float k = 1f - (float) Math.exp(-d * 6f);
        s.sweep += (t[0] - s.sweep) * k;
        s.lift += (t[1] - s.lift) * k;
        s.swingSweep += (t[2] - s.swingSweep) * k;
        s.swingLift += (t[3] - s.swingLift) * k;
        s.beat += (t[4] - s.beat) * (1f - (float) Math.exp(-d * 10f));
        s.phase = (s.phase + s.beat * d) % (2 * Math.PI * 1000);
        if (onGround) {
            if (!s.wasGround && s.air > 0.35f) { s.kick = Math.max(s.kick, 16f); s.flare = Math.min(s.flare, -14f); }
            s.air = 0f;
        } else {
            if (s.wasGround && dy > 0f && !flying) { s.kick = Math.max(s.kick, 28f); s.flare = Math.min(s.flare, -10f); }
            s.air += d;
        }
        s.wasGround = onGround;
        if (hurt) { s.kick = Math.max(s.kick, 20f); s.flare = Math.min(s.flare, -22f); }
        float fade = (float) Math.exp(-d * 5f);
        s.kick *= fade; s.flare *= fade;
        float rate = Float.isNaN(s.lastYaw) || d <= 0f ? 0f : wrap(yaw - s.lastYaw) / d;
        s.lastYaw = yaw;
        s.turn += (Math.max(-14f, Math.min(14f, -rate * 0.05f)) - s.turn) * (1f - (float) Math.exp(-d * 8f));
        s.walkPos = walkPos; s.walkAmount = walkAmount;
    }

    /** How far back one wing is swept (launcher degrees); left = the wing on the player's left. */
    public static float sweep(State s, boolean left) {
        float v = s.sweep + s.swingSweep * (float) Math.sin(s.phase) + s.flare + s.turn * (left ? 1f : -1f);
        return Math.max(-10f, Math.min(85f, v));
    }

    /** How far one wing's tip is raised (launcher degrees). */
    public static float lift(State s, boolean left) {
        float step = 4f * (float) Math.sin(s.walkPos * 0.6662f) * Math.max(0f, Math.min(1f, s.walkAmount));
        float v = s.lift + s.swingLift * (float) Math.sin(s.phase + 0.6) + s.kick + step;
        return Math.max(-35f, Math.min(45f, v));
    }

    private static float wrap(float a) { float x = a % 360f; if (x > 180f) x -= 360f; if (x < -180f) x += 360f; return x; }
}
