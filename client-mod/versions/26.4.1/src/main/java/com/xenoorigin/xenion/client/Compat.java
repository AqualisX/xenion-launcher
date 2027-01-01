package com.xenoorigin.xenion.client;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.textures.FilterMode;
import com.mojang.renderpearl.api.textures.GpuTexture;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import com.xenoorigin.xenion.client.mixin.OverlayTextureAccessor;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.social.EntityPortraitWidget;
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

/** What the shared 26.x code needs that 26.4.1 does its own way (each version has its own copy of this class). */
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

    /** The hotbar and all around it are hidden (F1). */
    public static boolean hudHidden(Minecraft mc) { return mc.gui.hud.isHidden(); }

    /** A short line of text above the hotbar. */
    public static void note(Minecraft mc, net.minecraft.network.chat.Component text, boolean rainbow) { mc.gui.hud.setOverlayMessage(text, rainbow); }

    public static net.minecraft.client.gui.components.ChatComponent chat(Minecraft mc) { return mc.gui.hud.getChat(); }
    public static net.minecraft.client.gui.components.toasts.ToastManager toasts(Minecraft mc) { return mc.gui.toastManager(); }
    public static void setScreen(Minecraft mc, net.minecraft.client.gui.screens.Screen s) { mc.gui.setScreen(s); }

    public static Identifier effectSprite(net.minecraft.core.Holder<net.minecraft.world.effect.MobEffect> e) { return net.minecraft.client.gui.Hud.getMobEffectSprite(e); }

    // ---- the pause menu's ways out

    /** The name of the screen that opens your world to friends, and the screen itself. */
    public static final String WORLD = "options.worldOptions.button";
    public static boolean canOpenWorld(Minecraft mc) { return true; }
    public static net.minecraft.client.gui.screens.Screen world(net.minecraft.client.gui.screens.Screen from, Minecraft mc) { return new net.minecraft.client.gui.screens.WorldOptionsScreen(from, mc.level); }
    public static net.minecraft.client.gui.screens.Screen options(net.minecraft.client.gui.screens.Screen from, Minecraft mc) { return new net.minecraft.client.gui.screens.options.OptionsScreen(from, mc.options); }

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

    // ---- drawing in the world

    public static net.minecraft.client.Camera camera(Minecraft mc) { return mc.gameRenderer.mainCamera(); }
    public static com.mojang.blaze3d.pipeline.RenderTarget target(Minecraft mc) { return mc.gameRenderer.mainRenderTarget(); }
    public static void rotate(com.mojang.blaze3d.vertex.PoseStack pose, org.joml.Quaternionf by) { pose.rotate(by); }
    static void swing(net.minecraft.client.player.LocalPlayer p) { p.swing(net.minecraft.world.InteractionHand.MAIN_HAND, net.minecraft.world.item.component.SwingAnimation.DEFAULT, false); }

    // ---- the world

    static int dye(DyeColor c) { return CommonColors.TEXTURE_TINT_COLORS.pick(c); }

    static SoundEvent glassBreak() { return SoundEvents.GLASS.breakSound().orElseThrow().value(); }
    static SoundEvent snowBreak() { return SoundEvents.POWDER_SNOW.breakSound().orElseThrow().value(); }

    /** Our own pictures and shaders, from our folder or jar. */
    static net.minecraft.server.packs.repository.Pack.ResourcesSupplier resources(java.nio.file.Path root) {
        return new net.minecraft.server.packs.repository.Pack.ResourcesSupplier() {
            @Override public net.minecraft.server.packs.PackMetadataResources openMetadata(net.minecraft.server.packs.PackLocationInfo i) { return new net.minecraft.server.packs.PathPackResources(i, root); }
            @Override public java.util.stream.Stream<net.minecraft.server.packs.PackResources> openResources(net.minecraft.server.packs.PackLocationInfo i, net.minecraft.server.packs.repository.Pack.Metadata m) { return java.util.stream.Stream.of(new net.minecraft.server.packs.PathPackResources(i, root)); }
        };
    }
}
