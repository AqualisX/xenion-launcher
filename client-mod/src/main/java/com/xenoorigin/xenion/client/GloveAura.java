package com.xenoorigin.xenion.client;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * The vampire gloves' aura, the same as on the launcher's Home (GloveAura.kt): red and dark mist
 * curling round each hand, a few rising sparks, and three bats circling the player. Worked out
 * from the time only, so it costs nothing to keep. Positions are the launcher's model pixels
 * (y up, front +z): mist and sparks in the arm's space, bats round the body.
 */
public final class GloveAura {
    private GloveAura() {}

    public enum Kind { MIST, SPARK, BAT }

    /** arm: 1 right, -1 left, 0 the body. size = half the width in model pixels. */
    public record Bit(Kind kind, int arm, float x, float y, float z, float size, float r, float g, float b, float a, int frame) {}

    public static final int MIST = 26, SPARKS = 7, BATS = 3;

    private static final float[][] SEEDS = new float[2 * (MIST + SPARKS)][];
    static {
        Random r = new Random(7);
        for (int i = 0; i < SEEDS.length; i++) {
            SEEDS[i] = new float[]{
                r.nextFloat() * 2f * (float) Math.PI, 2.2f + r.nextFloat() * 2.4f, r.nextFloat() * 8f, 0.5f + r.nextFloat() * 0.7f,
                0.8f + r.nextFloat() * 0.9f, 0.9f + r.nextFloat() * 1.4f, r.nextFloat() < 0.3f ? 1f : 0f};
        }
    }

    /** Everything to draw at [t] seconds; [aw] = arm width (4 or 3). Bats come first. */
    public static List<Bit> at(double t, float aw) {
        List<Bit> out = new ArrayList<>(BATS + SEEDS.length);
        for (int i = 0; i < BATS; i++) {
            float a = (float) (t * (0.7 + 0.12 * i) + i * 2.1);
            float r = 11.5f + 1.5f * i;
            float y = 15f + 3f * i + 1.2f * (float) Math.sin(t * 2.3 + i);
            int frame = (int) Math.floor(t * 8 + i) & 1;
            out.add(new Bit(Kind.BAT, 0, (float) Math.cos(a) * r, y, (float) Math.sin(a) * r, 1.5f - 0.2f * i, 1, 1, 1, 1, frame));
        }
        for (int side : new int[]{1, -1}) {
            float cx = -side * (4f + aw / 2f);   // right arm (1) is at -x
            int base = side == 1 ? 0 : MIST + SPARKS;
            for (int i = 0; i < MIST + SPARKS; i++) {
                float[] s = SEEDS[base + i];
                boolean spark = i >= MIST, dark = s[6] > 0.5f;
                float a = s[0] + (float) (t * s[3]);
                float climb = (float) ((s[2] + t * s[4] * (spark ? 2.2 : 1.0)) % 8.0);
                float fade = (float) Math.sin(Math.PI * climb / 8f);
                float x = cx + (float) Math.cos(a) * s[1], y = 10.5f + climb, z = (float) Math.sin(a) * s[1];
                if (spark) out.add(new Bit(Kind.SPARK, side, x, y, z, 0.22f, 1f, dark ? 0.55f : 0.24f, dark ? 0.6f : 0.31f, 0.9f * fade, 0));
                else if (dark) out.add(new Bit(Kind.MIST, side, x, y, z, s[5], 0.27f, 0f, 0.05f, 0.38f * fade, 0));
                else out.add(new Bit(Kind.MIST, side, x, y, z, s[5], 0.75f, 0.05f, 0.14f, 0.34f * fade, 0));
            }
        }
        return out;
    }
}
