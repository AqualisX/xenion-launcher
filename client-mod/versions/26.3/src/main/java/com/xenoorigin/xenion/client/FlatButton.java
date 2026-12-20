package com.xenoorigin.xenion.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;

/**
 * A flat Aqualis button for our own screens: a plain fill with a 1 px rounded edge, no stone
 * texture. PRIMARY is white with dark text, NORMAL a faint light fill, DANGER red text.
 */
public class FlatButton extends Button {
    public enum Kind { PRIMARY, NORMAL, DANGER }

    private final Kind kind;

    public FlatButton(int x, int y, int w, int h, Component label, OnPress press, Kind kind) {
        super(x, y, w, h, label, press, DEFAULT_NARRATION);
        this.kind = kind;
    }

    @Override
    protected void extractContents(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
        boolean hot = isHoveredOrFocused() && active;
        int x = getX(), y = getY(), w = getWidth(), h = getHeight();
        int bg = switch (kind) {
            case PRIMARY -> hot ? 0xFFFFFFFF : 0xFFE6E8EC;
            case DANGER -> hot ? 0x40E5484D : 0x14FFFFFF;
            default -> hot ? 0x2EFFFFFF : 0x14FFFFFF;
        };
        if (!active) bg = 0x0DFFFFFF;
        round(g, x, y, w, h, bg);
        if (kind != Kind.PRIMARY) {
            int line = hot ? 0x40FFFFFF : 0x1FFFFFFF;
            g.fill(x + 1, y, x + w - 1, y + 1, line);
            g.fill(x + 1, y + h - 1, x + w - 1, y + h, line);
            g.fill(x, y + 1, x + 1, y + h - 1, line);
            g.fill(x + w - 1, y + 1, x + w, y + h - 1, line);
        }
        int fg = switch (kind) {
            case PRIMARY -> 0xFF0B0B0D;
            case DANGER -> 0xFFFF8A8D;
            default -> 0xFFF2F3F5;
        };
        if (!active) fg = 0xFF6B6E75;
        Font font = Minecraft.getInstance().font;
        String text = getMessage().getString();
        int max = w - 8;
        if (font.width(text) > max) text = font.plainSubstrByWidth(text, Math.max(0, max - font.width("…"))) + "…";
        g.text(font, text, x + (w - font.width(text)) / 2, y + (h - 8) / 2 + 1, fg, false);
    }

    /** A filled box with its corners cut by one pixel, which reads as slightly rounded. */
    public static void round(GuiGraphicsExtractor g, int x, int y, int w, int h, int color) {
        g.fill(x + 1, y, x + w - 1, y + h, color);
        g.fill(x, y + 1, x + 1, y + h - 1, color);
        g.fill(x + w - 1, y + 1, x + w, y + h - 1, color);
    }
}
