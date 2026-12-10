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
        g.fillGradient(0, 0, pw, height, 0xE6081428, 0xE60B1F45);
        g.fill(pw, 0, pw + 1, height, 0x5536C6FF);
        // soft glow along the edge, breathing slowly
        double t = (System.currentTimeMillis() % 4000L) / 4000.0;
        int glow = (int) (0x18 + 0x18 * (0.5 + 0.5 * Math.sin(t * Math.PI * 2)));
        g.fillGradient(pw + 1, 0, pw + 9, height, (glow << 24) | 0x36C6FF, 0x0036C6FF);

        int cx = pw / 2;
        int head = header(height);
        if (head >= 52) {
            int lw = head >= 74 ? 64 : 44, lh = lw * LOGO_H / LOGO_W;
            int bob = (int) Math.round(Math.sin(t * Math.PI * 2) * 1.5);
            int top = Math.max(6, buttonsTop - head) + bob;
            g.blit(RenderPipelines.GUI_TEXTURED, LOGO, cx - lw / 2, top, 0f, 0f, lw, lh, LOGO_W, LOGO_H, LOGO_W, LOGO_H);
            Component name = Component.literal("AQUALIS").withStyle(ChatFormatting.BOLD);
            g.drawCenteredString(font, name, cx, top + lh + 4, 0xFFFFFFFF);
        } else {
            Component name = Component.literal("AQUALIS").withStyle(ChatFormatting.BOLD);
            g.drawCenteredString(font, name, cx, Math.max(4, buttonsTop - 14), 0xFFFFFFFF);
        }
        // accent underline
        g.fill(cx - 14, buttonsTop - 5, cx + 14, buttonsTop - 4, ACCENT);
        String v = version();
        if (height >= 220) {
            g.drawString(font, "Aqualis Client" + (v.isEmpty() ? "" : " " + v), 8, height - 12, 0x99B8C7E0, false);
        }
    }
}
