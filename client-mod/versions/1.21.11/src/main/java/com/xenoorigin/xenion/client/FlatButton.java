package com.xenoorigin.xenion.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;

/**
 * A flat Fenix button for our own screens, drawn with {@link Glass} in the player's theme:
 * PRIMARY in the accent colour, NORMAL a glass fill, DANGER turning red on hover.
 */
public class FlatButton extends Button {
    public enum Kind { PRIMARY, NORMAL, DANGER }

    private final Kind kind;
    /** One of the icons in {@link Glass}, or -1. */
    private final int icon;
    private float hover;
    private long last;

    public FlatButton(int x, int y, int w, int h, Component label, OnPress press, Kind kind) { this(x, y, w, h, label, press, kind, -1); }

    public FlatButton(int x, int y, int w, int h, Component label, OnPress press, Kind kind, int icon) {
        super(x, y, w, h, label, press, DEFAULT_NARRATION);
        this.kind = kind;
        this.icon = icon;
    }

    @Override
    protected void renderContents(GuiGraphics g, int mouseX, int mouseY, float delta) {
        long now = System.nanoTime();
        float dt = last == 0 ? 0f : (now - last) / 1e9f;
        last = now;
        hover = Glass.ease(hover, isHoveredOrFocused() && active ? 1f : 0f, dt);
        Glass.Kind k = kind == Kind.PRIMARY ? Glass.Kind.PRIMARY : kind == Kind.DANGER ? Glass.Kind.DANGER : Glass.Kind.NORMAL;
        if (icon >= 0) Glass.tile(g, getX(), getY(), getWidth(), getHeight(), getWidth() < 40 ? "" : getMessage().getString(), k, hover, active, icon);
        else Glass.button(g, getX(), getY(), getWidth(), getHeight(), getMessage().getString(), k, hover, active, "");
    }

    /** A filled box with its corners cut by one pixel, which reads as slightly rounded. */
    public static void round(GuiGraphics g, int x, int y, int w, int h, int color) {
        g.fill(x + 1, y, x + w - 1, y + h, color);
        g.fill(x, y + 1, x + 1, y + h - 1, color);
        g.fill(x + w - 1, y + 1, x + w, y + h - 1, color);
    }
}
