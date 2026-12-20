package com.xenoorigin.xenion.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;

/** Low HP Warning: a red glow at the screen edges that beats like a heart while your health is low. */
public final class LowHp {
    private LowHp() {}

    private static long lastBeat;
    private static float shown;
    private static long lastFrame;
    /** For the preview clips: pretend health is low until then. */
    static long demoUntil;

    public static void render(GuiGraphicsExtractor g) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer p = mc.player;
        long now = System.currentTimeMillis();
        float dt = lastFrame == 0 ? 0.016f : Math.min(0.1f, (now - lastFrame) / 1000f);
        lastFrame = now;
        boolean low = false;
        float hp = 20f;
        if (p != null && AqualisConfig.on("low_hp") && !p.isCreative() && !p.isSpectator() && !p.isDeadOrDying()) {
            float at = 2f * parse(AqualisConfig.str("low_hp_at", "4"));
            hp = p.getHealth() + p.getAbsorptionAmount();
            low = hp <= at || now < demoUntil;
            if (now < demoUntil) hp = 5f;
        }
        shown += ((low ? 1f : 0f) - shown) * (1f - (float) Math.exp(-dt * 6));
        if (shown < 0.01f || mc.gui.hud.isHidden()) return;

        // a beat: faster when health is lower
        float period = 0.55f + 0.1f * Math.min(8f, hp);
        float t = ((now % (long) (period * 1000)) / 1000f) / period;
        float beat = (float) (Math.exp(-t * 9) + 0.6 * Math.exp(-Math.max(0, t - 0.18f) * 9) * (t > 0.18f ? 1 : 0));
        float a = shown * (0.35f + 0.45f * Math.min(1f, beat));
        int w = g.guiWidth(), h = g.guiHeight();
        int depth = Math.max(18, h / 6);
        int steps = 12;
        for (int i = 0; i < steps; i++) {
            float f = 1f - i / (float) steps;
            int col = argb(a * f * f * 0.9f, 0xE01010);
            int d0 = depth * i / steps, d1 = depth * (i + 1) / steps;
            g.fill(0, d0, w, d1, col);                 // top
            g.fill(0, h - d1, w, h - d0, col);         // bottom
            g.fill(d0, d1, d1, h - d1, col);           // left
            g.fill(w - d1, d1, w - d0, h - d1, col);   // right
        }
        if (low && !"off".equals(AqualisConfig.str("low_hp_text", "on"))) {
            Font font = mc.font;
            String s = "LOW HP";
            g.pose().pushMatrix();
            g.pose().translate(w / 2f, h / 2f - 34);
            float sc = 1.2f + 0.1f * Math.min(1f, beat);
            g.pose().scale(sc, sc);
            g.text(font, s, -font.width(s) / 2, 0, argb(shown, 0xFF5A5A), true);
            g.pose().popMatrix();
        }
        if (low && "on".equals(AqualisConfig.str("low_hp_sound", "on")) && now - lastBeat > period * 1000 && mc.level != null && p != null) {
            lastBeat = now;
            mc.level.playLocalSound(p.getX(), p.getY(), p.getZ(), SoundEvents.WARDEN_HEARTBEAT, SoundSource.PLAYERS, 0.6f, 1.1f, false);
        }
    }

    private static float parse(String v) {
        try { return Float.parseFloat(v); } catch (NumberFormatException e) { return 4f; }
    }

    private static int argb(float a, int rgb) {
        int al = Math.max(0, Math.min(255, Math.round(a * 255)));
        return (al << 24) | (rgb & 0xFFFFFF);
    }
}
