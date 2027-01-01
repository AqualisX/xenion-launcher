package com.xenoorigin.xenion.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;

/**
 * Drawing for the mods you see while you play: rounded plates, bars and text that can sit between
 * pixels, so they glide instead of stepping. Everything fades together through {@link #alpha}.
 */
final class Draw {
    private Draw() {}

    /** How visible the block being drawn is; every colour here is multiplied by it. */
    static float alpha = 1f;

    static final int PLATE = 0x75090C12, EDGE = 0x1FFFFFFF;

    private static Identifier sprite(String name) { return Identifier.fromNamespaceAndPath("xenion-client", "glass/" + name); }

    static int c(int argb) { return alpha >= 1f ? argb : Anim.color(alpha, argb); }

    /** A rounded box at any position and size (the corners stay round). */
    static void round(GuiGraphicsExtractor g, float x, float y, float w, float h, int r, int argb) { shape(g, x, y, w, h, r, argb, false); }

    /** The thin edge of a rounded box. */
    static void edge(GuiGraphicsExtractor g, float x, float y, float w, float h, int r, int argb) { shape(g, x, y, w, h, r, argb, true); }

    private static void shape(GuiGraphicsExtractor g, float x, float y, float w, float h, int r, int argb, boolean edge) {
        int col = c(argb);
        if (w < 0.5f || h < 0.5f || (col >>> 24) == 0) return;
        int wi = Math.max(1, Math.round(w)), hi = Math.max(1, Math.round(h));
        g.pose().pushMatrix();
        g.pose().translate(x, y);
        g.pose().scale(w / wi, h / hi);
        if (edge) Glass.rim(g, 0, 0, wi, hi, r, col); else Glass.box(g, 0, 0, wi, hi, r, col);
        g.pose().popMatrix();
    }

    /** A bar with round ends, any size: progress, music bars, lines. */
    static void bar(GuiGraphicsExtractor g, float x, float y, float w, float h, int argb) {
        int col = c(argb);
        if (w <= 0.05f || h <= 0.05f || (col >>> 24) == 0) return;
        float k = Math.min(w, h) / 10f;
        int wi = Math.max(10, Math.round(w / k)), hi = Math.max(10, Math.round(h / k));
        g.pose().pushMatrix();
        g.pose().translate(x, y);
        g.pose().scale(w / wi, h / hi);
        Glass.box(g, 0, 0, wi, hi, 4, col);
        g.pose().popMatrix();
    }

    /** A bar on a darker track, {@code p} from 0 to 1. */
    static void meter(GuiGraphicsExtractor g, float x, float y, float w, float h, float p, int argb) {
        bar(g, x, y, w, h, 0x38FFFFFF);
        if (p > 0.001f) bar(g, x, y, Math.max(h, w * Anim.clamp(p)), h, argb);
    }

    /** The dark plate behind a block, when the HUD look is "Box". */
    static void plate(GuiGraphicsExtractor g, float w, float h) {
        if (!Hud.box()) return;
        panel(g, 0, 0, w, h);
    }

    static void panel(GuiGraphicsExtractor g, float x, float y, float w, float h) {
        round(g, x, y + 1, w, h, 4, 0x24000000);
        round(g, x, y, w, h, 4, PLATE);
        edge(g, x, y, w, h, 4, EDGE);
    }

    static void text(GuiGraphicsExtractor g, String s, float x, float y, int argb) { text(g, s, x, y, argb, Hud.shadow()); }

    static void text(GuiGraphicsExtractor g, String s, float x, float y, int argb, boolean shadow) {
        int col = c(argb);
        if ((col >>> 24) < 8 || s.isEmpty()) return;
        Font font = Minecraft.getInstance().font;
        int xi = (int) x, yi = (int) y;
        if (xi == x && yi == y) { g.text(font, s, xi, yi, col, shadow); return; }
        g.pose().pushMatrix();
        g.pose().translate(x, y);
        g.text(font, s, 0, 0, col, shadow);
        g.pose().popMatrix();
    }

    static void small(GuiGraphicsExtractor g, String s, float x, float y, float scale, int argb) {
        g.pose().pushMatrix();
        g.pose().translate(x, y);
        g.pose().scale(scale, scale);
        text(g, s, 0, 0, argb);
        g.pose().popMatrix();
    }

    static int width(String s) { return Minecraft.getInstance().font.width(s); }

    /** A value whose digits roll over when it changes. {@code key} remembers it between frames. */
    static void roll(GuiGraphicsExtractor g, String key, String s, float x, float y, int argb) {
        long ms = System.currentTimeMillis();
        Anim.Roll r = Anim.roll(key, s, ms);
        float all = r.progress(ms);
        if (all >= 1f) { text(g, s, x, y, argb); return; }
        if (r.whole) {
            float e = Anim.easeOut(all);
            text(g, r.before, x, y - 4f * e, Anim.color(1f - e, argb));
            text(g, s, x, y + 4f * (1f - e), Anim.color(e, argb));
            return;
        }
        float at = x;
        for (int i = 0; i < s.length(); i++) {
            int right = s.length() - 1 - i;
            String ch = s.substring(i, i + 1);
            float t = r.progress(right, ms);
            if (t >= 1f) text(g, ch, at, y, argb);
            else {
                float e = Anim.easeOut(t);
                char was = r.old(right);
                if (was != 0) text(g, String.valueOf(was), at, y - r.dir * 5f * e, Anim.color((1f - e) * (1f - e), argb));
                text(g, ch, at, y + r.dir * 5f * (1f - e), Anim.color(e, argb));
            }
            at += width(ch);
        }
    }

    static void sprite(GuiGraphicsExtractor g, Identifier id, int x, int y, int w, int h, int argb) { g.blitSprite(Compat.TEXTURED, id, x, y, w, h, c(argb)); }

    /** One of our own shapes ("ring", "arrow"), centred on x, y. */
    static void mark(GuiGraphicsExtractor g, String name, float x, float y, float size, int argb) {
        g.pose().pushMatrix();
        g.pose().translate(x - size / 2, y - size / 2);
        g.pose().scale(size / 16f, size / 16f);
        sprite(g, sprite(name), 0, 0, 16, 16, argb);
        g.pose().popMatrix();
    }

    /** A straight line with soft edges between two points of the screen. */
    static void glow(GuiGraphicsExtractor g, float x1, float y1, float x2, float y2, float width, int argb) { line(g, x1, y1, x2, y2, width, argb, true); }

    static void line(GuiGraphicsExtractor g, float x1, float y1, float x2, float y2, float width, int argb) { line(g, x1, y1, x2, y2, width, argb, false); }

    private static void line(GuiGraphicsExtractor g, float x1, float y1, float x2, float y2, float width, int argb, boolean soft) {
        double dx = x2 - x1, dy = y2 - y1;
        float len = (float) Math.hypot(dx, dy);
        int col = c(argb);
        if (len < 0.2f || len > 1e5f || (col >>> 24) == 0) return;
        g.pose().pushMatrix();
        g.pose().translate(x1, y1);
        g.pose().rotate((float) Math.atan2(dy, dx));
        g.pose().translate(0, -width / 2);
        g.pose().scale(len, width);
        if (soft) g.blitSprite(Compat.TEXTURED, sprite("soft"), 0, 0, 1, 1, col); else g.fill(0, 0, 1, 1, col);
        g.pose().popMatrix();
    }

    /** An item at any size; items can't fade, so they come in once the rest is half there. */
    static void item(GuiGraphicsExtractor g, ItemStack st, float x, float y, float size) {
        if (alpha < 0.5f || st.isEmpty()) return;
        g.pose().pushMatrix();
        g.pose().translate(x, y);
        g.pose().scale(size / 16f, size / 16f);
        g.item(st, 0, 0);
        g.pose().popMatrix();
    }
}
