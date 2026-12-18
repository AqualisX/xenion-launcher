package com.xenoorigin.xenion.client;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * The vampire wings' aura, the same as on the launcher (WingAura.kt): red and dark mist dripping
 * off the skin's scalloped edges and drifting down, and two bats circling the wings. Drawn with our
 * own soft quads (the gloves' mist and bat pictures), never the game's particles. Worked out from
 * the time only. Positions are the game's model space in blocks (y down, back +z).
 */
public final class WingAura {
    private WingAura() {}

    /** wing: index of the wing piece it rides on, or -1 for the body. */
    public record Spot(GloveAura.Bit bit, int wing, float x, float y, float z) {}

    public static final int MIST = 18, BATS = 2;

    private static final float[][] SEEDS = new float[2 * MIST][];
    static {
        Random r = new Random(23);
        for (int i = 0; i < SEEDS.length; i++) {
            // edge spot (0..1), start of life, speed, size, dark?, sideways drift
            SEEDS[i] = new float[]{r.nextFloat(), r.nextFloat(), 0.22f + r.nextFloat() * 0.18f, 0.9f + r.nextFloat() * 1.1f,
                r.nextFloat() < 0.25f ? 1f : 0f, r.nextFloat() * 2f - 1f};
        }
    }

    /** Everything to draw at [t] seconds for these wings (each wing's edge points, 3 floats each). Bats come first. */
    public static List<Spot> at(double t, List<float[]> edges) {
        List<Spot> out = new ArrayList<>(BATS + SEEDS.length);
        for (int i = 0; i < BATS; i++) {
            double a = t * (0.85 + 0.2 * i) + i * Math.PI;
            float r = 0.95f + 0.2f * i;
            float x = (float) Math.cos(a) * r;
            float z = 0.45f + (float) Math.sin(a) * r * 0.75f;              // centred behind the back
            float y = -0.15f - 0.2f * i + 0.08f * (float) Math.sin(t * 2.6 + i); // around the shoulders
            int frame = (int) Math.floor(t * 8 + i) & 1;
            out.add(new Spot(new GloveAura.Bit(GloveAura.Kind.BAT, 0, 0, 0, 0, 1.4f - 0.15f * i, 1, 1, 1, 1, frame), -1, x, y, z));
        }
        for (int w = 0; w < edges.size() && w < 2; w++) {
            float[] e = edges.get(w);
            int n = e.length / 3;
            if (n == 0) continue;
            for (int i = 0; i < MIST; i++) {
                float[] s = SEEDS[w * MIST + i];
                double life = (s[1] + t * s[2]) % 1.0;
                int k = Math.min(n - 1, (int) (s[0] * n));
                float fade = (float) Math.sin(Math.PI * life);
                float x = e[k * 3] + s[5] * 0.08f * (float) life;
                float y = e[k * 3 + 1] + 0.38f * (float) life;           // drips down (game y is down)
                float z = e[k * 3 + 2] + 0.10f * (float) life;           // and drifts back
                float size = s[3] * (1.0f + 1.6f * (float) life);
                boolean dark = s[4] > 0.5f;
                GloveAura.Bit b = dark
                    ? new GloveAura.Bit(GloveAura.Kind.MIST, 0, 0, 0, 0, size, 0.35f, 0f, 0.06f, 0.42f * fade, 0)
                    : new GloveAura.Bit(GloveAura.Kind.MIST, 0, 0, 0, 0, size, 0.95f, 0.08f, 0.20f, 0.45f * fade, 0);
                out.add(new Spot(b, w, x, y, z));
            }
        }
        return out;
    }
}
