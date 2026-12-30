package com.xenoorigin.xenion.client;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import com.mojang.renderpearl.api.textures.FilterMode;
import com.mojang.renderpearl.api.textures.GpuSampler;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import com.xenoorigin.xenion.client.mixin.OverlayTextureAccessor;
import com.xenoorigin.xenion.client.mixin.PauseScreenAccessor;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.material.FogType;

/** What the shared 26.x code needs that 26.3 does its own way (26.4.1 has its own copy of this class). */
public final class Compat {
    private Compat() {}

    // ---- screens

    /** Pictures on screens. */
    public static final RenderPipeline TEXTURED = RenderPipelines.GUI_TEXTURED;

    /** The pointer is on it, or the keyboard picked it. */
    public static boolean lit(AbstractWidget w) { return w.isHoveredOrFocused(); }

    /** Shows or hides the hotbar and all around it; returns whether it was there. */
    public static boolean hud(Minecraft mc, boolean on) { boolean was = !mc.gui.hud.isHidden(); if (was != on) mc.gui.hud.toggle(); return was; }

    /** What is on the screen, and what covers it (the game's own loading screen). */
    public static net.minecraft.client.gui.screens.Screen screen(Minecraft mc) { return mc.gui.screen(); }
    public static net.minecraft.client.gui.screens.Overlay overlay(Minecraft mc) { return mc.gui.overlay(); }

    public static boolean shown(AbstractWidget w) { return w.visible; }
    public static void show(AbstractWidget w, boolean on) { w.visible = on; }

    public static int mouseX(GuiGraphicsExtractor g) {
        Minecraft mc = Minecraft.getInstance();
        return (int) mc.mouseHandler.getScaledXPos(mc.getWindow());
    }

    public static int mouseY(GuiGraphicsExtractor g) {
        Minecraft mc = Minecraft.getInstance();
        return (int) mc.mouseHandler.getScaledYPos(mc.getWindow());
    }

    /** The player standing in a box and looking at the pointer. */
    public static void figure(GuiGraphicsExtractor g, int x0, int y0, int x1, int y1, int size, LivingEntity who) {
        InventoryScreen.extractEntityInInventoryFollowsMouse(g, x0, y0, x1, y1, size, 0.0625f, mouseX(g), mouseY(g), who);
    }

    /** The game greys its own quit button out while it saves, so it has to know ours. */
    public static void quitButton(PauseScreen screen, Button quit) { ((PauseScreenAccessor) screen).aqualis$quit(quit); }

    // ---- pictures on the GPU

    private static final class Picture extends DynamicTexture {
        Picture(String label, NativeImage img, boolean smooth) {
            super(() -> label, img);
            if (smooth) this.sampler = RenderSystem.getSamplerCache().getRepeat(FilterMode.LINEAR);
        }
    }

    /** A picture our own drawing uses directly. */
    public static final class Tex {
        private final Picture p;
        private Tex(Picture p) { this.p = p; }
        public GpuTextureView view() { return p.getTextureView(); }
        public GpuSampler sampler() { return p.getSampler(); }
        /** Shows another picture of the same size (and takes it over). */
        public void set(NativeImage img) { p.setPixels(img); p.upload(); }
    }

    static Tex texture(String label, NativeImage img, boolean smooth) { return new Tex(new Picture(label, img, smooth)); }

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

    // ---- the world

    /** The see-through textured pipeline the game draws the End sky with: what our skybox needs. */
    static void skyPipeline(RenderPass pass) { pass.setPipeline(RenderSystem.getCompiledPipeline(RenderPipelines.END_SKY)); }

    /** The camera is in plain air (not in water, lava or powder snow). */
    static boolean inAir(Camera camera) { return camera.getFluidInCamera() == FogType.ATMOSPHERIC; }

    static int dye(DyeColor c) { return c.getTextureDiffuseColor(); }

    static SoundEvent glassBreak() { return SoundEvents.GLASS_BREAK; }
    static SoundEvent snowBreak() { return SoundEvents.POWDER_SNOW_BREAK; }
}
