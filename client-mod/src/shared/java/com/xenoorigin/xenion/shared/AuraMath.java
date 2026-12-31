package com.xenoorigin.xenion.shared;

import java.util.Random;

/**
 * The Shop's auras: where every little thing is at a moment, worked out from the time alone. The app and
 * the game both compile this one file, so an aura looks the same in the lobby and in a world. Drawn with our
 * own pictures (textures/cosmetic/auras.png), never the game's particles.
 *
 * Places are model pixels round the player: y up from the feet, front +z, 32 to the top of the head.
 */
public final class AuraMath {
    private AuraMath() {}

    /** One thing: which picture, x y z of its middle, half its width and height, its turn (radians), r g b a. */
    public static final int STRIDE = 11;
    /** No aura has more things than this. */
    public static final int MOST = 64;

    // the pictures in auras.png (128x32): the light (square steps, no blur) is 32x32 on the left, the others 8x8 in a row beside it
    public static final int GLOW = 0, EMBER = 1, FLAME = 2, PETAL = 3, CURL = 4, FLAKE = 5, STAR = 6, SHARD = 7, FLY = 8;
    public static final float SHEET_W = 128f, SHEET_H = 32f;

    /** u0 v0 u1 v1 of a picture, 0..1. */
    public static float[] uv(int sprite) {
        if (sprite == GLOW) return new float[]{0f, 0f, 32f / SHEET_W, 1f};
        float u = 32f + (sprite - 1) * 8f;
        return new float[]{u / SHEET_W, 0f, (u + 8f) / SHEET_W, 8f / SHEET_H};
    }

    /** "embers", "petals", "fireflies", "frost". */
    public static final String[] KINDS = {"embers", "petals", "fireflies", "frost"};

    public static boolean known(String kind) {
        for (String k : KINDS) if (k.equals(kind)) return true;
        return false;
    }

    private static final float[][] SEEDS = new float[MOST][8];
    static {
        Random r = new Random(41);
        for (float[] s : SEEDS) for (int i = 0; i < s.length; i++) s[i] = r.nextFloat();
    }

    private static final float TAU = (float) (2 * Math.PI);

    /** Writes the aura at [t] seconds into [out] (at least MOST * STRIDE long); returns how many things. */
    public static int fill(String kind, double t, float[] out) {
        if (kind == null) return 0;
        return switch (kind) {
            case "embers" -> embers(t, out);
            case "petals" -> petals(t, out);
            case "fireflies" -> fireflies(t, out);
            case "frost" -> frost(t, out);
            default -> 0;
        };
    }

    /** Little fires round your feet, four more going round you, and square sparks rising and cooling from yellow to dark red. */
    private static int embers(double t, float[] o) {
        int n = 0;
        for (int i = 0; i < 6; i++) {
            float[] s = SEEDS[i];
            float a = i * TAU / 6f + 0.5f * s[0];
            float r = 6.6f + 2.4f * s[1];
            float tall = (1.5f + 0.7f * s[2]) * (1f + 0.14f * sin(t * (6 + 3 * s[3]) + i * 2));
            n = put(o, n, FLAME, cos(a) * r, tall + 0.1f, sin(a) * r, 1.5f + 0.4f * s[2], tall, 0f, 1f, 1f, 1f, 1f);
        }
        for (int i = 0; i < 4; i++) {
            float a = (float) (t * 0.7) + i * TAU / 4f;
            float y = 14f + 5f * (i % 2) + 2.2f * sin(t * 1.3 + i * 1.7);
            float r = 11.5f + 1.2f * sin(t * 0.8 + i);
            float tall = 2.1f * (1f + 0.12f * sin(t * 7.5 + i * 2.3));
            n = put(o, n, GLOW, cos(a) * r, y, sin(a) * r, 4f, 4f, 0f, 1f, 0.42f, 0.10f, 0.42f);
            n = put(o, n, FLAME, cos(a) * r, y, sin(a) * r, 2.1f, tall, 0f, 1f, 1f, 1f, 1f);
        }
        for (int i = 0; i < 30; i++) {
            float[] s = SEEDS[i + 12];
            float life = frac(s[1] + t * (0.16 + 0.17 * s[2]));
            float a = s[0] * TAU + (float) (t * 0.5) + 2.2f * life;
            float r = (5.4f + 5.4f * s[3]) * (1f - 0.35f * life);
            float size = (0.55f + 0.5f * s[4]) * (1f - 0.45f * life);
            float hot = clamp(1f - life * 1.9f), cool = clamp(life * 1.9f - 0.7f);
            n = put(o, n, EMBER, cos(a) * r, 0.5f + 34f * life, sin(a) * r, size * 2f, size * 2f, 0f,
                1f - 0.25f * cool, 0.42f + 0.42f * hot - 0.26f * cool, 0.10f + 0.28f * hot, hump(life));
        }
        return n;
    }

    /** Petals let go above you and tumble down on a slow turning breeze. */
    private static int petals(double t, float[] o) {
        int n = 0;
        for (int i = 0; i < 34; i++) {
            float[] s = SEEDS[i];
            float life = frac(s[1] + t * (0.085 + 0.05 * s[2]));
            float a = s[0] * TAU + (float) (t * 0.35) + 0.9f * sin(t * 0.9 + s[4] * 6);
            float r = 5.5f + 7.5f * s[3] + 1.4f * sin(t * 1.4 + s[5] * 9);
            float size = 1.25f + 0.75f * s[4];
            // it turns over as it falls, so its picture narrows and widens
            float over = 0.30f + 0.70f * Math.abs(cos((float) (t * (1.5 + s[5]) + s[0] * 7)));
            float deep = 0.75f + 0.25f * s[2];
            n = put(o, n, i % 3 == 2 ? CURL : PETAL, cos(a) * r, 38f - 38f * life + 0.6f * sin(t * 2.2 + i), sin(a) * r,
                size * over, size, 0.9f * sin(t * (0.8 + s[2]) + s[3] * 6), 1f, deep, 0.92f * deep + 0.08f, clamp(hump(life) * 1.5f));
        }
        return n;
    }

    /** Fireflies wandering round you, each lighting up in its own time. */
    private static int fireflies(double t, float[] o) {
        int n = 0;
        for (int i = 0; i < 18; i++) {
            float[] s = SEEDS[i];
            double w = 0.22 + 0.2 * s[1];
            float a = s[0] * TAU + (float) (t * w) * (i % 2 == 0 ? 1f : -1f) + 0.7f * sin(t * 0.7 + s[2] * 6);
            float r = 7.5f + 6f * s[3] + 1.5f * sin(t * 0.9 + s[4] * 8);
            float y = 5f + 27f * s[5] + 2.8f * sin(t * (0.6 + 0.4 * s[6]) + s[7] * 7);
            float lit = 0.5f + 0.5f * sin(t * (1.3 + 0.9 * s[4]) + s[6] * TAU);
            lit = 0.12f + 0.88f * lit * lit;
            float x = cos(a) * r, z = sin(a) * r;
            n = put(o, n, GLOW, x, y, z, 2.7f, 2.7f, 0f, 0.80f, 1f, 0.28f, 0.75f * lit);
            n = put(o, n, FLY, x, y, z, 0.8f, 0.8f, 0f, 1f, 1f, 0.62f + 0.3f * lit, 0.35f + 0.65f * lit);
        }
        return n;
    }

    /** Snowflakes in a leaning ring, shards of ice at your feet, and square snow drifting down. */
    private static int frost(double t, float[] o) {
        int n = 0;
        for (int i = 0; i < 6; i++) {
            float a = i * TAU / 6f - (float) (t * 0.35);
            float r = 8.6f + 0.9f * SEEDS[i][2];
            float tall = 1.9f + 0.9f * SEEDS[i][3];
            n = put(o, n, SHARD, cos(a) * r, tall + 0.4f + 0.7f * sin(t * 1.2 + i * 1.3), sin(a) * r, tall, tall, 0f, 0.90f, 0.97f, 1f, 1f);
        }
        for (int i = 0; i < 16; i++) {
            float[] s = SEEDS[i + 20];
            float a = i * TAU / 16f + (float) (t * 0.55);
            float r = 12.2f + 0.9f * sin(t * 0.8 + s[0] * 6);
            boolean big = i % 2 == 0;
            float size = big ? 1.5f + 0.35f * s[1] : 1.1f;
            n = put(o, n, big ? FLAKE : STAR, cos(a) * r, 18.5f + 4.2f * sin(a * 1.0 + 0.6) + 0.7f * sin(t * 1.7 + i), sin(a) * r,
                size, size, 0f, 0.90f, 0.97f, 1f, big ? 1f : 0.35f + 0.65f * Math.abs(sin(t * 2.1 + i)));
        }
        for (int i = 0; i < 18; i++) {
            float[] s = SEEDS[i + 40];
            float life = frac(s[1] + t * (0.09 + 0.05 * s[2]));
            float a = s[0] * TAU + 0.6f * sin(t * 0.7 + s[4] * 6);
            float r = 5f + 7f * s[3];
            float size = 0.7f + 0.5f * s[5];
            n = put(o, n, EMBER, cos(a) * r, 36f - 36f * life, sin(a) * r, size, size, 0f, 0.86f, 0.95f, 1f, 0.9f * hump(life));
        }
        return n;
    }

    private static int put(float[] o, int n, int sprite, float x, float y, float z, float hw, float hh, float turn, float r, float g, float b, float a) {
        int i = n * STRIDE;
        o[i] = sprite; o[i + 1] = x; o[i + 2] = y; o[i + 3] = z; o[i + 4] = hw; o[i + 5] = hh; o[i + 6] = turn;
        o[i + 7] = clamp(r); o[i + 8] = clamp(g); o[i + 9] = clamp(b); o[i + 10] = clamp(a);
        return n + 1;
    }

    /** 0 at both ends of a life, 1 through the middle. */
    private static float hump(float life) { return clamp(3.2f * sin(Math.PI * life)); }
    private static float frac(double v) { return (float) (v - Math.floor(v)); }
    private static float clamp(float v) { return v < 0f ? 0f : Math.min(v, 1f); }
    private static float sin(double v) { return (float) Math.sin(v); }
    private static float cos(float v) { return (float) Math.cos(v); }
}
