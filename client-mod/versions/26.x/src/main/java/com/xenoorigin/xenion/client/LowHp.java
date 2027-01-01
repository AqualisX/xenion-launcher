package com.xenoorigin.xenion.client;

import net.minecraft.client.Minecraft;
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
        // two soft layers from every edge: a wide faint one and a narrow strong one
        float depth = Math.max(22f, h / 4.5f) * (0.92f + 0.08f * Math.min(1f, beat));
        glow(g, w, h, Math.round(depth), argb(a * 0.5f, 0xE01010));
        glow(g, w, h, Math.round(depth * 0.45f), argb(a * 0.6f, 0xFF1414));
        if (!"off".equals(AqualisConfig.str("low_hp_text", "on"))) {
            String s = "LOW HP";
            float sc = 1.15f + 0.1f * Math.min(1f, beat);
            g.pose().pushMatrix();
            g.pose().translate(w / 2f, h / 2f - 32 + 4 * (1f - shown));
            g.pose().scale(sc, sc);
            Draw.alpha = shown;
            float tw = Draw.width(s) + 12;
            Draw.round(g, -tw / 2, -6.5f, tw, 13, 4, 0x8C2A0507);
            Draw.edge(g, -tw / 2, -6.5f, tw, 13, 4, Anim.color(0.4f + 0.6f * Math.min(1f, beat), 0xB3FF5A5A));
            Draw.text(g, s, -Draw.width(s) / 2f + 0.5f, -3.5f, 0xFFFF8A8A, false);
            Draw.alpha = 1f;
            g.pose().popMatrix();
        }
        if (low && "on".equals(AqualisConfig.str("low_hp_sound", "on")) && now - lastBeat > period * 1000 && mc.level != null && p != null) {
            lastBeat = now;
            mc.level.playLocalSound(p.getX(), p.getY(), p.getZ(), SoundEvents.WARDEN_HEARTBEAT, SoundSource.PLAYERS, 0.6f, 1.1f, false);
        }
    }

    /** A colour that fades inward from all four edges. */
    private static void glow(GuiGraphicsExtractor g, int w, int h, int depth, int argb) {
        int clear = argb & 0xFFFFFF;
        g.fillGradient(0, 0, w, depth, argb, clear);
        g.fillGradient(0, h - depth, w, h, clear, argb);
        // the game only fades up and down, so the sides are the same thing turned a quarter
        g.pose().pushMatrix();
        g.pose().translate(0, h);
        g.pose().rotate((float) -Math.PI / 2);
        g.fillGradient(0, 0, h, depth, argb, clear);
        g.pose().popMatrix();
        g.pose().pushMatrix();
        g.pose().translate(w, 0);
        g.pose().rotate((float) Math.PI / 2);
        g.fillGradient(0, 0, h, depth, argb, clear);
        g.pose().popMatrix();
    }

    private static float parse(String v) {
        try { return Float.parseFloat(v); } catch (NumberFormatException e) { return 4f; }
    }

    private static int argb(float a, int rgb) {
        int al = Math.max(0, Math.min(255, Math.round(a * 255)));
        return (al << 24) | (rgb & 0xFFFFFF);
    }
}
