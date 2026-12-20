package com.xenoorigin.xenion.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.Identifier;

/**
 * Drawing for the Aqualis glass screens: rounded panels with a light edge, buttons, chips and
 * text in the Aqualis UI font. Colours come from {@link GlassTheme}. The rounded shapes are white
 * nine-slice sprites (textures/gui/sprites/glass) tinted when drawn, so corners stay smooth.
 */
public final class Glass {
    public enum Weight { REGULAR, MEDIUM, SEMIBOLD }
    public enum Kind { PRIMARY, NORMAL, GHOST, DANGER }

    private static final FontDescription REGULAR = font("ui_regular");
    private static final FontDescription MEDIUM = font("ui_medium");
    private static final FontDescription SEMIBOLD = font("ui_semibold");

    private Glass() {}

    private static FontDescription font(String name) {
        return new FontDescription.Resource(Identifier.fromNamespaceAndPath("xenion-client", name));
    }

    private static Identifier sprite(String name) {
        return Identifier.fromNamespaceAndPath("xenion-client", "glass/" + name);
    }

    /** Text in the UI font. */
    public static Component text(String s, Weight w) {
        FontDescription f = w == Weight.SEMIBOLD ? SEMIBOLD : w == Weight.MEDIUM ? MEDIUM : REGULAR;
        return Component.literal(s).withStyle(Style.EMPTY.withFont(f));
    }

    public static int width(String s, Weight w) { return Minecraft.getInstance().font.width(text(s, w)); }

    public static void draw(GuiGraphicsExtractor g, String s, int x, int y, int color, Weight w) {
        g.text(Minecraft.getInstance().font, text(s, w), x, y, color, false);
    }

    public static void center(GuiGraphicsExtractor g, String s, int cx, int y, int color, Weight w) {
        draw(g, s, cx - width(s, w) / 2, y, color, w);
    }

    /** Cuts {@code s} with an ellipsis so it fits {@code max} pixels. */
    public static String fit(String s, int max, Weight w) {
        if (width(s, w) <= max) return s;
        Font font = Minecraft.getInstance().font;
        String cut = s;
        while (!cut.isEmpty() && font.width(text(cut + "…", w)) > max) cut = cut.substring(0, cut.length() - 1);
        return cut + "…";
    }

    /** A plain rounded box in one colour. Radius 0 draws a square fill. */
    public static void box(GuiGraphicsExtractor g, int x, int y, int w, int h, int r, int argb) {
        if (w <= 0 || h <= 0 || (argb >>> 24) == 0) return;
        if (r <= 0) { g.fill(x, y, x + w, y + h, argb); return; }
        int rr = Math.min(r, Math.min(w, h) / 2);
        String n = rr <= 4 ? "fill_r4" : rr <= 6 ? "fill_r6" : "fill_r10";
        g.blitSprite(RenderPipelines.GUI_TEXTURED, sprite(n), x, y, w, h, argb);
    }

    /** The 1 px light edge of a rounded box, brighter along the top. */
    public static void rim(GuiGraphicsExtractor g, int x, int y, int w, int h, int r, int argb) {
        if (w <= 0 || h <= 0 || (argb >>> 24) == 0) return;
        if (r <= 0) {
            g.fill(x, y, x + w, y + 1, argb);
            g.fill(x, y + h - 1, x + w, y + h, argb);
            g.fill(x, y + 1, x + 1, y + h - 1, argb);
            g.fill(x + w - 1, y + 1, x + w, y + h - 1, argb);
            return;
        }
        int rr = Math.min(r, Math.min(w, h) / 2);
        String n = rr <= 4 ? "rim_r4" : rr <= 6 ? "rim_r6" : "rim_r10";
        g.blitSprite(RenderPipelines.GUI_TEXTURED, sprite(n), x, y, w, h, argb);
    }

    /** A glass panel: soft shadow, tinted fill, a sheen across the top and the light edge. */
    public static void panel(GuiGraphicsExtractor g, int x, int y, int w, int h) {
        int r = GlassTheme.radius(2);
        int sh = GlassTheme.shadow();
        if ((sh >>> 24) != 0 && r > 0) g.blitSprite(RenderPipelines.GUI_TEXTURED, sprite("shadow"), x - 12, y - 10, w + 24, h + 26, sh);
        box(g, x, y, w, h, r, GlassTheme.panel());
        int sheen = GlassTheme.sheen();
        if ((sheen >>> 24) != 0) g.blitSprite(RenderPipelines.GUI_TEXTURED, sprite("sheen"), x + 1, y + 1, w - 2, Math.min(h / 2, 60), sheen);
        rim(g, x, y, w, h, r, GlassTheme.rim(false));
    }

    /** A card or row inside a panel. */
    public static void card(GuiGraphicsExtractor g, int x, int y, int w, int h, boolean hot) {
        int r = GlassTheme.radius(1);
        box(g, x, y, w, h, r, GlassTheme.card(hot));
        rim(g, x, y, w, h, r, hot ? GlassTheme.rim(true) : GlassTheme.line());
    }

    /** A card that is picked: accent edge and a faint accent fill. */
    public static void picked(GuiGraphicsExtractor g, int x, int y, int w, int h) {
        int r = GlassTheme.radius(1);
        box(g, x, y, w, h, r, GlassTheme.accentAlpha(0x2E));
        rim(g, x, y, w, h, r, GlassTheme.accent());
    }

    /**
     * A button. {@code t} is the hover amount from 0 to 1, so callers can ease it.
     * {@code icon} is one glyph drawn before the label, or empty.
     */
    public static void button(GuiGraphicsExtractor g, int x, int y, int w, int h, String label, Kind kind, float t, boolean active, String icon) {
        int r = GlassTheme.radius(1);
        int fg;
        switch (kind) {
            case PRIMARY -> {
                int base = GlassTheme.accent();
                box(g, x, y, w, h, r, active ? GlassTheme.mix(base, 0xFFFFFFFF, 0.14f * t) : GlassTheme.accentAlpha(0x59));
                if (GlassTheme.style() != GlassTheme.Style.BLOCK) {
                    g.blitSprite(RenderPipelines.GUI_TEXTURED, sprite("sheen"), x + 1, y + 1, w - 2, h / 2, 0x26FFFFFF);
                }
                rim(g, x, y, w, h, r, 0x40FFFFFF);
                fg = GlassTheme.onAccent();
            }
            case DANGER -> {
                box(g, x, y, w, h, r, GlassTheme.mix(GlassTheme.card(false), 0x40E5484D, t));
                rim(g, x, y, w, h, r, GlassTheme.mix(GlassTheme.line(), 0x99E5484D, t));
                fg = GlassTheme.mix(GlassTheme.text(), 0xFFFF7A7E, t);
            }
            case GHOST -> {
                if (t > 0.01f) box(g, x, y, w, h, r, GlassTheme.mix(0x00FFFFFF & GlassTheme.card(true), GlassTheme.card(true), t));
                fg = GlassTheme.mix(GlassTheme.textDim(), GlassTheme.text(), t);
            }
            default -> {
                box(g, x, y, w, h, r, GlassTheme.mix(GlassTheme.card(false), GlassTheme.card(true), t));
                rim(g, x, y, w, h, r, GlassTheme.mix(GlassTheme.rim(false), GlassTheme.rim(true), t));
                fg = GlassTheme.text();
            }
        }
        if (!active) fg = GlassTheme.textFaint();
        Weight wt = kind == Kind.PRIMARY ? Weight.SEMIBOLD : Weight.MEDIUM;
        int iconW = icon == null || icon.isEmpty() ? 0 : Minecraft.getInstance().font.width(Component.literal(icon)) + 4;
        String s = fit(label, w - 10 - iconW, wt);
        int total = iconW + width(s, wt);
        int tx = x + (w - total) / 2, ty = y + (h - 8) / 2;
        if (iconW > 0) g.text(Minecraft.getInstance().font, Component.literal(icon), tx, ty, fg, false);
        draw(g, s, tx + iconW, ty, fg, wt);
    }

    /** A pill-shaped toggle between choices; returns nothing, callers hit-test with {@link #segment}. */
    public static void segments(GuiGraphicsExtractor g, int x, int y, int w, int h, String[] labels, int picked) {
        int r = GlassTheme.radius(1);
        box(g, x, y, w, h, r, GlassTheme.card(false));
        rim(g, x, y, w, h, r, GlassTheme.line());
        int n = labels.length, seg = (w - 4) / n;
        for (int i = 0; i < n; i++) {
            int sx = x + 2 + i * seg;
            boolean on = i == picked;
            if (on) box(g, sx, y + 2, seg, h - 4, Math.max(0, r - 2), GlassTheme.accent());
            int fg = on ? GlassTheme.onAccent() : GlassTheme.textDim();
            Weight wt = on ? Weight.SEMIBOLD : Weight.MEDIUM;
            String s = fit(labels[i], seg - 6, wt);
            center(g, s, sx + seg / 2, y + (h - 8) / 2, fg, wt);
        }
    }

    /** Which segment of a {@link #segments} control is at mouse x, or -1. */
    public static int segment(int x, int w, int n, double mx) {
        int seg = (w - 4) / n;
        int i = (int) Math.floor((mx - x - 2) / seg);
        return i >= 0 && i < n ? i : -1;
    }

    /** A switch: a rounded track with a knob, accent when on. {@code t} eases from 0 (off) to 1 (on). */
    public static void toggle(GuiGraphicsExtractor g, int x, int y, float t) {
        int w = 22, h = 12;
        box(g, x, y, w, h, 6, GlassTheme.mix(GlassTheme.card(true), GlassTheme.accent(), t));
        int kx = x + 2 + Math.round((w - 12) * t);
        box(g, kx, y + 2, 8, 8, 4, 0xFFFFFFFF);
    }

    /** A thin progress bar with an accent fill, p from 0 to 1. */
    public static void progress(GuiGraphicsExtractor g, int x, int y, int w, float p) {
        box(g, x, y, w, 3, 0, GlassTheme.line());
        int fw = Math.round(w * Math.max(0f, Math.min(1f, p)));
        if (fw > 0) g.fill(x, y, x + fw, y + 3, GlassTheme.accent());
    }

    /** True when the point is inside the box. */
    public static boolean in(double mx, double my, int x, int y, int w, int h) {
        return mx >= x && my >= y && mx < x + w && my < y + h;
    }

    /** Moves {@code v} toward {@code target} at a speed that does not depend on the frame rate. */
    public static float ease(float v, float target, float dtSeconds) {
        float k = 1f - (float) Math.exp(-14.0 * Math.max(0f, dtSeconds));
        return v + (target - v) * k;
    }
}
