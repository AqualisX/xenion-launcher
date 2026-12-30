package com.xenoorigin.xenion.client;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.textures.FilterMode;
import com.mojang.renderpearl.api.textures.GpuSampler;
import com.mojang.renderpearl.api.textures.GpuTexture;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import com.xenoorigin.xenion.client.mixin.OverlayTextureAccessor;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.social.EntityPortraitWidget;
import net.minecraft.client.renderer.SkyRenderer;
import net.minecraft.client.renderer.pipeline.RenderPipelines;
import net.minecraft.client.renderer.texture.ExternalTextureProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureResources;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.ARGB;
import net.minecraft.util.CommonColors;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.material.FogType;

/** What the shared 26.x code needs that 26.4.1 does its own way (26.3 has its own copy of this class). */
public final class Compat {
    private Compat() {}

    // ---- screens

    /** Pictures on screens. */
    public static final GuiPipeline TEXTURED = GuiPipeline.TEXTURED;

    /** The pointer is on it, or the keyboard picked it. */
    public static boolean lit(AbstractWidget w) { return w.isHighlighted(); }

    /** Shows or hides the hotbar and all around it; returns whether it was there. */
    public static boolean hud(Minecraft mc, boolean on) { boolean was = !mc.gui.hud.isHidden(); if (was != on) mc.gui.hud.toggle(); return was; }

    /** What is on the screen, and what covers it (the game's own loading screen). */
    public static net.minecraft.client.gui.screens.Screen screen(Minecraft mc) { return mc.gui.screen(); }
    public static net.minecraft.client.gui.screens.Overlay overlay(Minecraft mc) { return mc.gui.overlay(); }

    public static boolean shown(AbstractWidget w) { return w.isVisible(); }
    public static void show(AbstractWidget w, boolean on) { w.setVisible(on); }

    public static int mouseX(GuiGraphicsExtractor g) { return g.mouseX(); }
    public static int mouseY(GuiGraphicsExtractor g) { return g.mouseY(); }

    /** The player standing in a box and looking at the pointer. */
    public static void figure(GuiGraphicsExtractor g, int x0, int y0, int x1, int y1, int size, LivingEntity who) {
        EntityPortraitWidget.extractEntityInInventoryFollowsMouse(g, x0, y0, x1, y1, size, 0.0625f, who);
    }

    /** 26.4.1 no longer keeps its own quit button, so there is nothing to tell it. */
    public static void quitButton(PauseScreen screen, Button quit) { }

    // ---- pictures on the GPU

    /** A picture our own drawing uses directly. */
    public static final class Tex {
        private final TextureResources res;
        private Tex(TextureResources res) { this.res = res; }
        public GpuTextureView view() { return res.textureView(); }
        public GpuSampler sampler() { return res.sampler(); }
        /** Shows another picture of the same size (and takes it over). */
        public void set(NativeImage img) {
            upload(img, res.texture());
            img.close();
        }
    }

    private static void upload(NativeImage img, GpuTexture to) {
        img.writeToGpuTexture(RenderSystem.getDevice().createCommandEncoder(), to);
    }

    private static TextureResources resources(String label, NativeImage img, boolean smooth) {
        TextureResources r = smooth
            ? TextureResources.from2dImage(() -> label, img, RenderSystem.getSamplerCache().getRepeat(FilterMode.LINEAR))
            : TextureResources.from2dImage(() -> label, img);
        img.close(); // the GPU has its own copy now
        return r;
    }

    static Tex texture(String label, NativeImage img, boolean smooth) { return new Tex(resources(label, img, smooth)); }

    /** Gives a picture to the game under this name. {@code smooth} draws it without blocky pixels. */
    static void register(Identifier id, String label, NativeImage img, boolean smooth) {
        Minecraft.getInstance().getTextureManager().registerProvider(id, new ExternalTextureProvider(resources(label, img, smooth)));
    }

    /** Our own copy of the hurt-tint texture: the game closes its own right after painting it once. */
    private static TextureResources hurt;

    static void hurtColor(OverlayTexture overlay, int argb) {
        try (NativeImage img = new NativeImage(16, 16, false)) {
            for (int y = 0; y < 16; y++) for (int x = 0; x < 16; x++) {
                img.setPixel(x, y, y < 8 ? argb : ARGB.white((int) ((1f - x / 15f * 0.75f) * 255f)));
            }
            OverlayTextureAccessor o = (OverlayTextureAccessor) overlay;
            if (hurt != null && o.aqualis$view() == hurt.textureView()) { upload(img, hurt.texture()); return; }
            GpuTextureView old = o.aqualis$view();
            hurt = resources("Fenix hurt tint", img, false);
            o.aqualis$setView(hurt.textureView());
            old.close();
        }
    }

    // ---- the world

    /** The see-through textured pipeline the game draws the End sky with: what our skybox needs. */
    static void skyPipeline(RenderPass pass) {
        var end = RenderPipelines.sky(new RenderPipelines.SkyParameters(SkyRenderer.SkyElement.END_SKY));
        pass.setPipeline(RenderSystem.getCompiledPipeline(end, pass.activeSubpass()));
    }

    /** The camera is in plain air (not in water, lava or powder snow). */
    static boolean inAir(Camera camera) { return camera.getFogType() == FogType.ATMOSPHERIC; }

    static int dye(DyeColor c) { return CommonColors.TEXTURE_TINT_COLORS.pick(c); }

    static SoundEvent glassBreak() { return SoundEvents.GLASS.breakSound().orElseThrow().value(); }
    static SoundEvent snowBreak() { return SoundEvents.POWDER_SNOW.breakSound().orElseThrow().value(); }
}
