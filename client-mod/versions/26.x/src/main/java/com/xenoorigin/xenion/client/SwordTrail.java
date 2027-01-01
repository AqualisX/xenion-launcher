package com.xenoorigin.xenion.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * Custom Sword Trail: a coloured slash that follows your swing in first person. Drawn on your
 * screen only, over the world, and gone a quarter of a second later.
 */
public final class SwordTrail {
    private SwordTrail() {}

    private static long swingAt;
    private static int flip;
    private static final float LENGTH = 0.42f;

    /** You swung (see MinecraftMixin.startAttack). */
    public static void swing() {
        Minecraft mc = Minecraft.getInstance();
        if (!AqualisConfig.on("sword_trail") || mc.player == null) return;
        if (!"all".equals(AqualisConfig.str("trail_items", "weapons"))) {
            ItemStack st = mc.player.getMainHandItem();
            boolean weapon = st.is(ItemTags.SWORDS) || st.is(ItemTags.AXES) || st.is(Items.TRIDENT) || st.is(Items.MACE);
            if (!weapon) return;
        }
        long now = System.currentTimeMillis();
        if (now - swingAt < 120) return; // one trail per swing, not per click
        swingAt = now;
        flip++;
    }

    private static int color(float along) {
        switch (AqualisConfig.str("trail_color", "aqua")) {
            case "white": return 0xFFFFFF;
            case "red": return 0xFF4A4A;
            case "gold": return 0xFFC94A;
            case "purple": return 0xB57BFF;
            case "rainbow": return net.minecraft.util.Mth.hsvToRgb((along * 0.8f + System.currentTimeMillis() / 2000f) % 1f, 0.7f, 1f) & 0xFFFFFF;
            default: return 0x7FD4FF;
        }
    }

    public static void render(GuiGraphicsExtractor g) {
        Minecraft mc = Minecraft.getInstance();
        if (swingAt == 0 || mc.gui.hud.isHidden() || !mc.options.getCameraType().isFirstPerson()) return;
        float t = (System.currentTimeMillis() - swingAt) / 1000f / LENGTH;
        if (t < 0f || t >= 1f) return;
        int w = g.guiWidth(), h = g.guiHeight();
        // the arc of the blade's tip: from upper right, across the crosshair, down to the lower left
        float cx = w * 0.52f, cy = h * 1.08f, r = h * 0.6f;
        float from = (float) Math.toRadians(-28), to = (float) Math.toRadians(-160);
        boolean back = (flip & 1) == 0 && "alternate".equals(AqualisConfig.str("trail_dir", "same"));
        float ease = 1f - (float) Math.pow(1f - Math.min(1f, t * 1.2f), 2);
        float head = ease, tail = Math.max(0f, ease - 0.55f) + Math.max(0f, t - 0.65f) * 1.6f;
        if (tail >= head) return;
        int n = 44;
        float fade = t < 0.6f ? 1f : Anim.clamp(1f - (t - 0.6f) / 0.4f);
        for (int i = 0; i < n; i++) {
            float a0 = tail + (head - tail) * i / n, a1 = tail + (head - tail) * (i + 1.04f) / n;
            float along = (i + 0.5f) / n; // 0 at the tail, 1 at the head
            double ang0 = from + (to - from) * (back ? 1 - a0 : a0), ang1 = from + (to - from) * (back ? 1 - a1 : a1);
            float x0 = cx + (float) Math.cos(ang0) * r, y0 = cy + (float) Math.sin(ang0) * r;
            float x1 = cx + (float) Math.cos(ang1) * r, y1 = cy + (float) Math.sin(ang1) * r;
            // the shape of a blade: thin at the tail, full near the front, pointed at the tip
            float tip = Math.min(1f, (1f - along) / 0.1f);
            float width = (2f + 22f * along * along) * (0.25f + 0.75f * tip);
            int rgb = color(along);
            Draw.glow(g, x0, y0, x1, y1, width * 1.5f, argb(fade * along * 0.45f, rgb));
            Draw.glow(g, x0, y0, x1, y1, width * 0.8f, argb(fade * along * 0.7f, rgb));
            Draw.glow(g, x0, y0, x1, y1, Math.max(0.8f, width * 0.28f), argb(fade * along, 0xFFFFFF));
        }
    }

    private static int argb(float a, int rgb) {
        int al = Math.max(0, Math.min(255, Math.round(a * 255)));
        return (al << 24) | (rgb & 0xFFFFFF);
    }
}
