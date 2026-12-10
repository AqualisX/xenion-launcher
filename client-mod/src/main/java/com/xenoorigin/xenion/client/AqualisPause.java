package com.xenoorigin.xenion.client;

import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

/**
 * The Aqualis pause menu: a panel on the left with the Aqualis logo and the buttons
 * (see PauseScreenMixin). Buttons that belong to the launcher (Client settings, Waypoints, Discord)
 * send "ui <token> <action>" to the launcher over loopback; the launcher opens its own screens,
 * and opens only its own Discord invite.
 */
public final class AqualisPause {
    public static final Identifier LOGO = Identifier.fromNamespaceAndPath("xenion-client", "textures/gui/logo.png");
    private static final int LOGO_W = 256, LOGO_H = 154;
    private static final int ACCENT = 0xFF36C6FF;
    private static String version;

    private AqualisPause() {}

    /** On unless the player turned it off in the Client menu. */
    public static boolean enabled() { return AqualisConfig.on("pause_menu"); }

    /** The launcher that started this game can hear us. */
    public static boolean linked() { return AqualisConfig.token.length() >= 16; }

    /** Asks the launcher to open one of its screens: "menu", "waypoints" or "discord". */
    public static void ask(String action) {
        if (linked()) FpsMeter.send("ui " + AqualisConfig.token + " " + action);
    }

    /** Panel width for this screen width. */
    public static int panelWidth(int screenW) { return Math.max(150, Math.min(196, screenW / 3)); }

    /** Height of the logo block above the buttons. */
    public static int header(int screenH) { return screenH >= 300 ? 74 : screenH >= 250 ? 52 : 18; }

    private static String version() {
        if (version == null) {
            version = FabricLoader.getInstance().getModContainer("xenion-client")
                .map(m -> m.getMetadata().getVersion().getFriendlyString()).orElse("");
        }
        return version;
    }

    /** Draws the panel behind the buttons, the logo and the name. Called before the buttons draw. */
    public static void render(GuiGraphics g, Font font, int width, int height, int buttonsTop) {
        int pw = panelWidth(width);
        g.fill(0, 0, pw, height, 0xF00B0B0D);
        g.fill(pw, 0, pw + 1, height, 0x1FFFFFFF);

        int x = 14;
        int head = header(height);
        if (head >= 52) {
            int lw = 22, lh = lw * LOGO_H / LOGO_W;
            int top = Math.max(8, buttonsTop - 30);
            g.blit(RenderPipelines.GUI_TEXTURED, LOGO, x, top, 0f, 0f, lw, lh, LOGO_W, LOGO_H, LOGO_W, LOGO_H);
            g.drawString(font, Component.literal("Aqualis").withStyle(ChatFormatting.BOLD), x + lw + 6, top + (lh - 8) / 2 + 1, 0xFFF2F3F5, false);
        } else {
            g.drawString(font, Component.literal("Aqualis").withStyle(ChatFormatting.BOLD), x, Math.max(4, buttonsTop - 14), 0xFFF2F3F5, false);
        }
        String v = version();
        if (height >= 220) {
            g.drawString(font, "Aqualis Client" + (v.isEmpty() ? "" : " " + v), x, height - 14, 0xFF6B6E75, false);
        }
    }
}
