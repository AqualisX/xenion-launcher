package com.xenoorigin.xenion.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;

/**
 * A small FPS readout in the top-left corner, sized for phone screens (the F3 screen
 * covers too much of a phone). Shows the current FPS and the lowest of the last 10
 * seconds, which is what a stutter feels like.
 */
public final class FpsHud {
    private static final int SAMPLES = 10;
    private static final int[] history = new int[SAMPLES];
    private static int filled = 0, next = 0, lastFps = -1;
    private static long lastSampleMs = 0;

    private FpsHud() {}

    public static void render(GuiGraphics g) {
        Minecraft mc = Minecraft.getInstance();
        int fps = mc.getFps();
        long now = System.currentTimeMillis();
        if (now - lastSampleMs >= 1000) {
            lastSampleMs = now;
            history[next] = fps;
            next = (next + 1) % SAMPLES;
            filled = Math.min(filled + 1, SAMPLES);
        }
        lastFps = fps;
        int low = fps;
        for (int i = 0; i < filled; i++) low = Math.min(low, history[i]);

        String text = fps + " FPS  low " + low;
        int color = fps >= 50 ? 0xFF8CF29B : fps >= 30 ? 0xFFF2D98C : 0xFFFF9A8F;
        int w = mc.font.width(text);
        float scale = 0.75f;
        g.pose().pushMatrix();
        g.pose().translate(4, 4);
        g.pose().scale(scale, scale);
        g.fill(-3, -3, w + 3, mc.font.lineHeight + 1, 0x99000000);
        g.drawString(mc.font, text, 0, 0, color, false);
        g.pose().popMatrix();
    }
}
