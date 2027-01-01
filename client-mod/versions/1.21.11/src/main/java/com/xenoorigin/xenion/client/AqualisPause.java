package com.xenoorigin.xenion.client;

import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;

/**
 * The Fenix pause menu: the player standing on the left and a full-height glass sheet on the
 * right: Back to Game, then tiles with icons (see PauseScreenMixin). Buttons that belong to the launcher
 * (Client settings, Waypoints, Discord) send "ui <token> <action>" to the launcher over loopback;
 * the launcher opens its own screens, and opens only its own Discord invite.
 */
public final class AqualisPause {
    public static final Identifier LOGO = Identifier.fromNamespaceAndPath("xenion-client", "textures/gui/logo.png");
    /** The same mark in its dark colours, for light glass. */
    public static final Identifier LOGO_INK = Identifier.fromNamespaceAndPath("xenion-client", "textures/gui/logo_ink.png");
    static final int LOGO_W = 256, LOGO_H = 256;
    /** Height of the logo row above the first button. */
    public static final int HEAD = 26;
    /** Space between the sheet's left edge and its buttons. */
    public static final int PAD = 14;
    private static final Identifier SHADOW = Identifier.fromNamespaceAndPath("xenion-client", "glass/shadow");
    private static String version;

    private AqualisPause() {}

    /** On unless the player turned it off ("Classic pause menu" in the Client menu). */
    public static boolean enabled() { return AqualisConfig.on("pause_menu"); }

    /** The launcher that started this game can hear us. */
    public static boolean linked() { return AqualisConfig.token.length() >= 16; }

    /** Asks the launcher to open one of its screens: "menu", "waypoints" or "discord". */
    public static void ask(String action) {
        if (linked()) FpsMeter.send("ui " + AqualisConfig.token + " " + action);
    }

    /** Width of the glass sheet on the right. */
    public static int sheetWidth(int screenW) { return Math.max(190, Math.min(250, screenW * 40 / 100)); }

    /** Left edge of the glass sheet. */
    public static int sheetX(int screenW) { return screenW - sheetWidth(screenW); }

    static String version() {
        if (version == null) {
            version = FabricLoader.getInstance().getModContainer("xenion-client")
                .map(m -> m.getMetadata().getVersion().getFriendlyString()).orElse("");
        }
        return version;
    }

    /**
     * Draws everything behind the buttons: the player and their name on the left, the glass sheet
     * with the logo on the right. Called before the buttons draw.
     */
    public static void render(GuiGraphics g, Font font, int width, int height, int mouseX, int mouseY, int buttonsTop) {
        Minecraft mc = Minecraft.getInstance();
        int sx = sheetX(width);

        // the player, standing on a soft shadow and turning to follow the pointer
        int cx = sx / 2;
        if (mc.player != null && sx >= 120) {
            int ph = Math.min(Math.min(height - 84, 190), sx);          // how tall the player stands
            int size = ph * 10 / 18;
            int boxTop = (height - 36 - ph) / 2, feet = boxTop + ph;
            int sw = size + size / 2;
            g.blitSprite(RenderPipelines.GUI_TEXTURED, SHADOW, cx - sw / 2, feet - 5, sw, 12, 0x66000000);
            // the figure is cut off at this box: room on every side for wings, capes and a turning body
            int room = ph * 3 / 4;
            InventoryScreen.renderEntityInInventoryFollowsMouse(g, cx - ph / 2 - room, boxTop - room, cx + ph / 2 + room, feet + room, size, 0.0625f, mouseX, mouseY, mc.player);
            String name = mc.player.getGameProfile().name();
            String where = mc.isLocalServer() ? "Singleplayer" : "Multiplayer";
            Glass.center(g, name, cx, feet + 10, 0xFFFFFFFF, Glass.Weight.SEMIBOLD);
            Glass.center(g, where, cx, feet + 21, 0xCCFFFFFF, Glass.Weight.REGULAR);
        }

        // the sheet: a glass panel running past the top, right and bottom edges so only its left edge shows
        Glass.panel(g, sx, -16, width - sx + 16, height + 32);
        int lw = 14, lh = lw * LOGO_H / LOGO_W, hx = sx + PAD, hy = buttonsTop - HEAD + (HEAD - lh) / 2 - 3;
        g.blit(RenderPipelines.GUI_TEXTURED, GlassTheme.light() ? LOGO_INK : LOGO, hx, hy, 0f, 0f, lw, lh, LOGO_W, LOGO_H, LOGO_W, LOGO_H);
        Glass.draw(g, "Fenix Client", hx + lw + 5, hy + (lh - 8) / 2, GlassTheme.text(), Glass.Weight.SEMIBOLD);

        String v = version();
        if (height >= 300 && !v.isEmpty()) {
            Glass.draw(g, "Fenix Client " + v, sx + PAD, height - 12, GlassTheme.textFaint(), Glass.Weight.REGULAR);
        }
    }
}
