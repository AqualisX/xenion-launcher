package com.xenoorigin.xenion.client;

import net.minecraft.client.gui.GuiGraphicsExtractor;

/**
 * Music Reactive HUD: the launcher listens to the sound your phone is playing (any app) and sends
 * how loud the beat and eight bands are, about 20 times a second ("beat" in {@link CommandLink}).
 * The HUD pulses on the beat, and the "music_hud" block draws the bands as bars.
 * Only levels arrive here, never the sound itself.
 */
public final class Music {
    private Music() {}

    private static volatile float beat;
    private static final float[] bands = new float[8];
    private static final float[] shown = new float[8];
    private static volatile long at;
    private static long lastFrame;
    private static float shownBeat;

    /** From the launcher: beat and bands in 0..100. */
    static void levels(String[] w, int from) {
        try {
            beat = clamp(Integer.parseInt(w[from]) / 100f);
            for (int i = 0; i < 8 && from + 1 + i < w.length; i++) bands[i] = clamp(Integer.parseInt(w[from + 1 + i]) / 100f);
            at = System.currentTimeMillis();
        } catch (NumberFormatException ignored) { }
    }

    private static float clamp(float v) { return Math.max(0f, Math.min(1f, v)); }

    private static boolean live() { return AqualisConfig.on("music_hud") && System.currentTimeMillis() - at < 600; }

    private static String style() { return AqualisConfig.str("music_style", "both"); }

    /** Every frame: ease the shown levels toward the latest ones. */
    public static void frame() {
        long now = System.currentTimeMillis();
        float dt = lastFrame == 0 ? 0.016f : Math.min(0.1f, (now - lastFrame) / 1000f);
        lastFrame = now;
        boolean on = live();
        float k = 1f - (float) Math.exp(-dt * 18);
        float down = 1f - (float) Math.exp(-dt * 6);
        float b = on ? beat : 0f;
        shownBeat += (b - shownBeat) * (b > shownBeat ? k : down);
        for (int i = 0; i < 8; i++) {
            float v = on ? bands[i] : 0f;
            shown[i] += (v - shown[i]) * (v > shown[i] ? k : down);
        }
    }

    /** How much bigger a HUD block is drawn right now (1 = normal). */
    static float pulse(String key) {
        if (key.equals("music_hud") || !AqualisConfig.on("music_hud") || style().equals("bars") || Hud.editing) return 1f;
        float amount = "strong".equals(AqualisConfig.str("music_pulse", "soft")) ? 0.12f : 0.06f;
        return 1f + amount * shownBeat;
    }

    /** Eight rounded bars that move with the music; at rest they are a row of dots. */
    static Hud.Block bars() {
        if (style().equals("pulse")) return null;
        boolean sample = Hud.editing && !live();
        return new Hud.Block() {
            public float w() { return 8 * 5 + 8; }
            public float h() { return 24; }
            public void draw(GuiGraphicsExtractor g, float w, float h) {
                int col = Hud.textColor();
                for (int i = 0; i < 8; i++) {
                    float v = sample ? 0.3f + 0.6f * (float) Math.abs(Math.sin(i * 1.3 + System.currentTimeMillis() / 300.0)) : shown[i];
                    float bh = 3.4f + v * (h - 8 - 3.4f);
                    Draw.bar(g, 4.8f + i * 5, h - 4 - bh, 3.4f, bh, Anim.color(0.45f + 0.55f * v, col));
                }
            }
        };
    }
}
