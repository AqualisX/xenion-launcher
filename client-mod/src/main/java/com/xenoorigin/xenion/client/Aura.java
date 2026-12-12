package com.xenoorigin.xenion.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.util.Mth;

/**
 * Aqualis Aura: soft coloured light that circles around you. With "Follows your combo" it starts
 * aqua and warms up to gold and red as your combo grows; a kill sends out a burst. The particles
 * are made on your phone only: other players don't see them.
 */
public final class Aura {
    private Aura() {}

    private static long lastStep;
    private static float phase;
    private static long burstAt;

    static void hit() { }

    static void kill() { burstAt = System.currentTimeMillis(); }

    private static int color() {
        switch (AqualisConfig.str("aura_color", "combo")) {
            case "aqua": return 0x7FD4FF;
            case "purple": return 0xB57BFF;
            case "gold": return 0xFFC94A;
            case "pink": return 0xFF7AC8;
            case "white": return 0xF2F3F5;
            default: {
                int c = Combat.combo;
                if (c >= 10) return 0xFF4A4A;
                if (c >= 6) return 0xFF9A3A;
                if (c >= 3) return 0xFFD84A;
                return 0x7FD4FF;
            }
        }
    }

    /** Every frame; particles are added in 50 ms steps. */
    public static void tick() {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer p = mc.player;
        ClientLevel l = mc.level;
        if (p == null || l == null || !AqualisConfig.on("aura") || p.isInvisible() || p.isSpectator()) return;
        long now = System.currentTimeMillis();
        if (now - lastStep < 50) return;
        lastStep = now;
        phase += 0.38f;
        int col = color();
        String style = AqualisConfig.str("aura_style", "ring");
        double x = p.getX(), y = p.getY(), z = p.getZ();
        float r = p.getBbWidth() * 0.9f + 0.25f;
        switch (style) {
            case "spiral": {
                for (int i = 0; i < 2; i++) {
                    float a = phase + i * Mth.PI;
                    double h = ((phase * 0.35 + i * 0.5) % 1.0) * p.getBbHeight();
                    l.addParticle(new DustParticleOptions(col, 1.1f), x + Mth.cos(a) * r, y + h, z + Mth.sin(a) * r, 0, 0.01, 0);
                }
                break;
            }
            case "sparkle": {
                for (int i = 0; i < 2; i++) {
                    double a = Math.random() * Mth.TWO_PI, h = Math.random() * p.getBbHeight();
                    l.addParticle(new DustParticleOptions(col, 0.9f), x + Math.cos(a) * r, y + h, z + Math.sin(a) * r, 0, 0.02, 0);
                }
                break;
            }
            default: { // a ring around your feet
                for (int i = 0; i < 4; i++) {
                    float a = phase + i * Mth.TWO_PI / 4f;
                    l.addParticle(new DustParticleOptions(col, 1.2f), x + Mth.cos(a) * r, y + 0.1, z + Mth.sin(a) * r, 0, 0, 0);
                }
            }
        }
        if (now - burstAt < 60) {
            for (int i = 0; i < 28; i++) {
                double a = i * Mth.TWO_PI / 28;
                l.addParticle(new DustParticleOptions(col, 1.1f), x + Math.cos(a) * 0.5, y + 1.0, z + Math.sin(a) * 0.5, Math.cos(a) * 2.5, 0.4, Math.sin(a) * 2.5);
            }
        }
    }
}
