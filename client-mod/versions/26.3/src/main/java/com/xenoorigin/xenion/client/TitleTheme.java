package com.xenoorigin.xenion.client;

import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.resources.Identifier;

import java.nio.file.Files;
import java.nio.file.Path;

/**
 * The Fenix look of the game's main menu: white liquid glass buttons (frosted or clear), a clean font,
 * the Fenix mark, name and version under the Minecraft logo, no splash text, and the background's credit.
 * Only on the title screen, only while "Fenix menu" is on.
 */
public final class TitleTheme {
    private TitleTheme() {}

    private static final FontDescription INTER = new FontDescription.Resource(Identifier.fromNamespaceAndPath("xenion-client", "inter"));
    private static final int TEX = 96, CORNER_TEX = 24;
    /** Where a button is being drawn right now (render thread), for its label. */
    public static GuiGraphicsExtractor current;
    private static String version;

    public static boolean active() {
        return AqualisConfig.on("title_screen") && Minecraft.getInstance().gui.screen() instanceof TitleScreen;
    }

    static boolean frosted() { return !"clear".equals(AqualisConfig.str("title_style", "frosted")); }

    public static Component text(String s) {
        return Component.literal(s).withStyle(st -> st.withFont(INTER));
    }

    /** A glass rounded rectangle, drawn in nine parts so the corners stay round at any size. */
    public static void glass(GuiGraphicsExtractor g, int x, int y, int w, int h, boolean lit) {
        String name = (frosted() ? "frosted" : "clear") + (lit ? "_hover" : "");
        Identifier id = Identifier.fromNamespaceAndPath("xenion-client", "textures/gui/title/" + name + ".png");
        int r = Math.max(2, Math.min(6, Math.min(w, h) / 3)); // corner in screen units
        int c = CORNER_TEX, mid = TEX - 2 * c;
        int iw = w - 2 * r, ih = h - 2 * r;
        // corners
        part(g, id, x, y, 0, 0, r, r, c, c);
        part(g, id, x + w - r, y, TEX - c, 0, r, r, c, c);
        part(g, id, x, y + h - r, 0, TEX - c, r, r, c, c);
        part(g, id, x + w - r, y + h - r, TEX - c, TEX - c, r, r, c, c);
        // edges and middle
        if (iw > 0) {
            part(g, id, x + r, y, c, 0, iw, r, mid, c);
            part(g, id, x + r, y + h - r, c, TEX - c, iw, r, mid, c);
        }
        if (ih > 0) {
            part(g, id, x, y + r, 0, c, r, ih, c, mid);
            part(g, id, x + w - r, y + r, TEX - c, c, r, ih, c, mid);
        }
        if (iw > 0 && ih > 0) part(g, id, x + r, y + r, c, c, iw, ih, mid, mid);
    }

    private static void part(GuiGraphicsExtractor g, Identifier id, int x, int y, int u, int v, int w, int h, int uw, int vh) {
        g.blit(RenderPipelines.GUI_TEXTURED, id, x, y, (float) u, (float) v, w, h, uw, vh, TEX, TEX);
    }

    /** A button's label in the clean font, centred, dark on frosted glass and white on clear glass. */
    public static void label(GuiGraphicsExtractor g, AbstractWidget b) {
        Font font = Minecraft.getInstance().font;
        // long translations end in "…" instead of running past the glass
        String msg = b.getMessage().getString();
        int max = b.getWidth() - 8;
        Component t = text(msg);
        if (font.width(t) > max) {
            while (msg.length() > 1 && font.width(text(msg + "…")) > max) msg = msg.substring(0, msg.length() - 1);
            t = text(msg.stripTrailing() + "…");
        }
        int color;
        if (frosted()) color = b.isActive() ? 0xFF101C2E : 0x99101C2E;
        else color = b.isActive() ? 0xFFFFFFFF : 0x99FFFFFF;
        int tw = font.width(t);
        int x = b.getX() + (b.getWidth() - tw) / 2, y = b.getY() + (b.getHeight() - 8) / 2;
        g.text(font, t, x, y, color, !frosted());
    }

    /** Under the Minecraft logo: the Fenix mark, "Fenix" and the app's version on a small glass pill. */
    public static void badge(GuiGraphicsExtractor g, int screenW, int top) {
        Font font = Minecraft.getInstance().font;
        Component name = text("Fenix Client"), ver = text(version());
        int mh = 10, mw = mh * AqualisPause.LOGO_W / AqualisPause.LOGO_H;
        int w = 8 + mw + 4 + font.width(name) + 4 + font.width(ver) + 8, h = 16;
        int x = (screenW - w) / 2;
        glass(g, x, top, w, h, false);
        g.blit(RenderPipelines.GUI_TEXTURED, frosted() ? AqualisPause.LOGO_INK : AqualisPause.LOGO, x + 8, top + 3, 0f, 0f, mw, mh, AqualisPause.LOGO_W, AqualisPause.LOGO_H, AqualisPause.LOGO_W, AqualisPause.LOGO_H);
        int tx = x + 8 + mw + 4, ty = top + 4;
        int main = frosted() ? 0xFF101C2E : 0xFFFFFFFF, soft = frosted() ? 0xAA101C2E : 0xBBFFFFFF;
        boolean shadow = !frosted(); // white text on clear glass needs it over a bright sky
        g.text(font, name, tx, ty, main, shadow);
        g.text(font, ver, tx + font.width(name) + 4, ty, soft, shadow);
    }

    /** The background's author, as its licence (CC BY 4.0) asks. */
    public static void credit(GuiGraphicsExtractor g, int screenW, int screenH) {
        if (!MenuPack.loaded) return;
        Font font = Minecraft.getInstance().font;
        Component t = text("Background: GAMING_SHORTS(RAMA) · CC BY 4.0");
        g.text(font, t, (screenW - font.width(t)) / 2, screenH - 20, 0xB3FFFFFF, true);
    }

    /** The launcher's version (config/aqualis-version.txt), or the mod's own when the launcher didn't say. */
    static String version() {
        if (version == null) {
            String v = "";
            try {
                Path p = AqualisConfig.dir().resolve("aqualis-version.txt");
                if (Files.isRegularFile(p)) v = Files.readString(p).trim();
            } catch (Exception ignored) { }
            if (!v.matches("[0-9]{1,3}(\\.[0-9]{1,3}){1,3}")) {
                v = FabricLoader.getInstance().getModContainer("xenion-client").map(m -> m.getMetadata().getVersion().getFriendlyString()).orElse("");
            }
            version = v;
        }
        return version;
    }
}
