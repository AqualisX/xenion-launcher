package com.xenoorigin.xenion.client;

import net.minecraft.client.Minecraft;

/**
 * Hit Color: the tint a mob or player flashes when it is hurt, in the colour you pick instead of red.
 * The game keeps that tint in a tiny 16 × 16 texture (the top half is the hurt colour), which
 * {@link Compat} repaints for this game version.
 */
public final class HitColor {
    private HitColor() {}

    private static final int VANILLA = 0xB2FF0000;

    static int chosen() {
        if (!AqualisConfig.on("hit_color")) return VANILLA;
        switch (AqualisConfig.str("hit_color_value", "aqua")) {
            case "blue": return 0xB23A7BFF;
            case "green": return 0xB23CE06A;
            case "purple": return 0xB2A05AFF;
            case "pink": return 0xB2FF5AC8;
            case "yellow": return 0xB2FFD23A;
            case "white": return 0xB2FFFFFF;
            case "black": return 0xC0101010;
            default: return 0xB240D8FF;
        }
    }

    /** Paints the hurt colour now (start of the game and whenever the setting changes). */
    public static void apply() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.gameRenderer == null) return;
        try {
            Compat.hurtColor(mc.gameRenderer.overlayTexture(), chosen());
        } catch (Throwable t) {
            System.out.println("[Fenix Client] hit colour: " + t);
        }
    }
}
