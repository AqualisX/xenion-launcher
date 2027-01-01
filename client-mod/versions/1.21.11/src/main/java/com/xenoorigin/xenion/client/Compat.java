package com.xenoorigin.xenion.client;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import com.xenoorigin.xenion.client.mixin.OverlayTextureAccessor;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;

/** What the shared code needs that this game version does its own way (each version has one of these). */
final class Compat {
    private Compat() {}

    /** Pictures on screens. */
    static final RenderPipeline TEXTURED = RenderPipelines.GUI_TEXTURED;

    /** The pointer is on it, or the keyboard picked it. */
    static boolean lit(AbstractWidget w) { return w.isHoveredOrFocused(); }

    /** Shows or hides the hotbar and all around it; returns whether it was there. */
    static boolean hud(Minecraft mc, boolean on) { boolean was = !mc.options.hideGui; mc.options.hideGui = !on; return was; }

    /** What is on the screen, and what covers it (the game's own loading screen). */
    static net.minecraft.client.gui.screens.Screen screen(Minecraft mc) { return mc.screen; }
    static net.minecraft.client.gui.screens.Overlay overlay(Minecraft mc) { return mc.getOverlay(); }

    /** The hotbar and all around it are hidden (F1). */
    static boolean hudHidden(Minecraft mc) { return mc.options.hideGui; }
    /** A short line of text above the hotbar. */
    static void note(Minecraft mc, net.minecraft.network.chat.Component text, boolean rainbow) { mc.gui.setOverlayMessage(text, rainbow); }
    static net.minecraft.client.Camera camera(Minecraft mc) { return mc.gameRenderer.getMainCamera(); }

    static boolean shown(AbstractWidget w) { return w.visible; }
    static void show(AbstractWidget w, boolean on) { w.visible = on; }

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
