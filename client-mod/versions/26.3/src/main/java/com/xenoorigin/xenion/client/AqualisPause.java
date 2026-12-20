package com.xenoorigin.xenion.client;

import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;

/**
 * The Aqualis pause menu: the player on the left, a glass panel of buttons on the right
 * (see PauseScreenMixin). Buttons that belong to the launcher (Client settings, Waypoints, Discord)
 * send "ui <token> <action>" to the launcher over loopback; the launcher opens its own screens,
 * and opens only its own Discord invite.
 */
public final class AqualisPause {
    public static final Identifier LOGO = Identifier.fromNamespaceAndPath("xenion-client", "textures/gui/logo.png");
    static final int LOGO_W = 256, LOGO_H = 202;
    /** Space from the panel's top edge to its first button: logo, name and "Paused". */
    public static final int HEAD = 40;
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

    /** Width of the button panel for this screen width. */
    public static int panelWidth(int screenW) { return Math.max(170, Math.min(210, screenW * 40 / 100)); }

    /** Left edge of the button panel. */
    public static int panelX(int screenW) { return screenW - panelWidth(screenW) - 10; }

    private static String version() {
        if (version == null) {
            version = FabricLoader.getInstance().getModContainer("xenion-client")
                .map(m -> m.getMetadata().getVersion().getFriendlyString()).orElse("");
        }
        return version;
    }

    /**
     * Draws everything behind the buttons: the player and their name on the left, the glass panel
     * with the logo on the right and, while open, the More panel. Called before the buttons draw.
     */
    public static void render(GuiGraphicsExtractor g, Font font, int width, int height, int mouseX, int mouseY,
                              int panelTop, int panelBottom, int[] more) {
        Minecraft mc = Minecraft.getInstance();
        int px = panelX(width), pw = panelWidth(width);

        // the player, turning to follow the pointer
        int left = 10, right = px - 10;
        if (mc.player != null && right - left >= 90) {
            int boxH = Math.min(height - 70, 190);
            int top = (height - boxH) / 2 - 10;
            int size = Math.max(30, boxH * 40 / 100);
            int cx = (left + right) / 2;
            int x0 = cx - boxH / 2, x1 = cx + boxH / 2;
            InventoryScreen.extractEntityInInventoryFollowsMouse(g, x0, top, x1, top + boxH, size, 0.0625f, mouseX, mouseY, mc.player);
            String name = mc.player.getGameProfile().name();
            String where = mc.isLocalServer() ? "Singleplayer" : "Multiplayer";
            int nw = Math.max(Glass.width(name, Glass.Weight.SEMIBOLD), Glass.width(where, Glass.Weight.REGULAR)) + 20;
            int ny = top + boxH - 26;
            Glass.box(g, cx - nw / 2, ny, nw, 28, GlassTheme.radius(1), GlassTheme.panel());
            Glass.rim(g, cx - nw / 2, ny, nw, 28, GlassTheme.radius(1), GlassTheme.line());
            Glass.center(g, name, cx, ny + 5, GlassTheme.text(), Glass.Weight.SEMIBOLD);
            Glass.center(g, where, cx, ny + 16, GlassTheme.textDim(), Glass.Weight.REGULAR);
        }

        // the button panel
        int top = Math.max(8, panelTop - HEAD), bottom = Math.min(height - 8, panelBottom + 12);
        Glass.panel(g, px, top, pw, bottom - top);
        int lw = 16, lh = lw * LOGO_H / LOGO_W, hx = px + 12, hy = top + 12;
        g.blit(RenderPipelines.GUI_TEXTURED, LOGO, hx, hy, 0f, 0f, lw, lh, LOGO_W, LOGO_H, LOGO_W, LOGO_H);
        Glass.draw(g, "Aqualis", hx + lw + 5, hy + (lh - 8) / 2, GlassTheme.text(), Glass.Weight.SEMIBOLD);
        String paused = "Paused";
        Glass.draw(g, paused, px + pw - 12 - Glass.width(paused, Glass.Weight.REGULAR), hy + (lh - 8) / 2, GlassTheme.textFaint(), Glass.Weight.REGULAR);

        // the More panel, to the left of the buttons
        if (more != null) Glass.panel(g, more[0], more[1], more[2], more[3]);

        String v = version();
        if (height >= 220 && !v.isEmpty()) {
            Glass.draw(g, "Aqualis Client " + v, 10, height - 14, GlassTheme.textFaint(), Glass.Weight.REGULAR);
        }
    }
}
