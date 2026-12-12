package com.xenoorigin.xenion.client;

import com.mojang.blaze3d.platform.NativeImage;
import com.xenoorigin.xenion.client.mixin.OverlayTextureAccessor;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;

/**
 * Hit Color: the tint a mob or player flashes when it is hurt, in the colour you pick instead of red.
 * The game keeps that tint in a tiny 16 × 16 texture (the top half is the hurt colour); this
 * repaints the top half and uploads it again.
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
            DynamicTexture tex = ((OverlayTextureAccessor) mc.gameRenderer.overlayTexture()).aqualis$texture();
            NativeImage img = tex.getPixels();
            if (img == null) return;
            int c = chosen();
            for (int y = 0; y < 8; y++) for (int x = 0; x < 16; x++) img.setPixel(x, y, c);
            tex.upload();
        } catch (Throwable t) {
            System.out.println("[Aqualis Client] hit colour: " + t);
        }
    }
}
