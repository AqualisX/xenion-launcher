package com.xenoorigin.xenion.client;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import com.xenoorigin.xenion.client.mixin.OverlayTextureAccessor;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;

/** What the shared code needs that this game version does its own way (each version has one of these). */
final class Compat {
    private Compat() {}

    private static final class Picture extends DynamicTexture {
        Picture(String label, NativeImage img, boolean smooth) {
            super(() -> label, img);
            if (smooth) this.sampler = RenderSystem.getSamplerCache().getRepeat(FilterMode.LINEAR);
        }
    }

    /** Gives a picture to the game under this name. {@code smooth} draws it without blocky pixels. */
    static void register(Identifier id, String label, NativeImage img, boolean smooth) {
        Minecraft.getInstance().getTextureManager().register(id, new Picture(label, img, smooth));
    }

    /** Repaints the game's hurt tint (the top half of a 16 × 16 texture) in this colour. */
    static void hurtColor(OverlayTexture overlay, int argb) {
        DynamicTexture tex = ((OverlayTextureAccessor) overlay).aqualis$texture();
        NativeImage img = tex.getPixels();
        if (img == null) return;
        for (int y = 0; y < 8; y++) for (int x = 0; x < 16; x++) img.setPixel(x, y, argb);
        tex.upload();
    }
}
