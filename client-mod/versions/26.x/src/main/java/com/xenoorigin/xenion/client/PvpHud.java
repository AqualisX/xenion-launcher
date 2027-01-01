package com.xenoorigin.xenion.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.server.packs.repository.Pack;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** The HUD blocks of the PvP tools (combo, reach, W-tap) and the resource pack list. */
final class PvpHud {
    private PvpHud() {}

    /** "COMBO" over a big number that pops when it goes up, and a line that runs out when the combo is about to end. */
    static Hud.Block combo() {
        final int n = Hud.editing && Combat.combo == 0 ? 5 : Combat.combo;
        long since = System.currentTimeMillis() - Combat.comboAt;
        String num = String.valueOf(n);
        int w = Math.max(44, Draw.width(num) * 2 + 14);
        return new Hud.Block() {
            public float w() { return w; }
            public float h() { return 35; }
            public void draw(GuiGraphicsExtractor g, float w, float h) {
                Draw.small(g, "COMBO", w / 2 - Draw.width("COMBO") * 0.35f + 0.3f, 4, 0.7f, Hud.dim());
                // white, then gold at 5 and red at 10, blending on the way
                float heat = Anim.to("combo.heat", n, 9f);
                int col = GlassTheme.mix(GlassTheme.mix(Hud.textColor(), 0xFFFACC15, heat / 5f), 0xFFFF5A5A, (heat - 5f) / 5f);
                float here = Anim.to("combo.on", n > 0 ? 1f : 0f, 10f);
                float pop = n == 0 ? 1f : 0.72f + 0.28f * Anim.spring(since / 1000f);
                g.pose().pushMatrix();
                g.pose().translate(w / 2, 19);
                g.pose().scale(2f * pop, 2f * pop);
                Draw.roll(g, "combo", num, -Draw.width(num) / 2f + 0.5f, -3.5f, Anim.color(0.45f + 0.55f * here, col));
                g.pose().popMatrix();
                float left = Hud.editing ? 0.7f : n == 0 ? 0f : 1f - since / 3000f;
                Draw.bar(g, 7, h - 5, w - 14, 1.6f, 0x30FFFFFF);
                if (here > 0.02f && left > 0f) Draw.bar(g, 7, h - 5, Math.max(1.6f, (w - 14) * Anim.clamp(left)), 1.6f, Anim.color(here, col));
            }
        };
    }

    /** "Reach 2.87 m" for your last landed hit: lights up on the hit and goes quiet after a few seconds. */
    static Hud.Block reach() {
        double r = Combat.reach;
        if (r < 0 && Hud.editing) r = 2.87;
        final boolean any = r >= 0;
        final String num = any ? String.format(Locale.US, "%.2f", r) : "-", unit = any ? " m" : "";
        long since = System.currentTimeMillis() - Combat.reachAt;
        int w = 2 * Hud.PAD - 1 + Draw.width("Reach ") + Draw.width(num) + Draw.width(unit);
        return new Hud.Block() {
            public float w() { return w; }
            public float h() { return Hud.LINE; }
            public void draw(GuiGraphicsExtractor g, float w, float h) {
                float fresh = Anim.to("reach.fresh", Hud.editing || (any && since < 4000) ? 1f : 0f, 5f);
                float flash = any ? Anim.clamp(1f - since / 450f) : 0f;
                float x = Hud.PAD;
                Draw.text(g, "Reach ", x, 3, Hud.dim());
                x += Draw.width("Reach ");
                Draw.roll(g, "reach", num, x, 3, Anim.color(0.55f + 0.45f * fresh, GlassTheme.mix(Hud.textColor(), 0xFF7FD4FF, flash)));
                Draw.text(g, unit, x + Draw.width(num), 3, Hud.dim());
            }
        };
    }

    /** W-tap: how many of your sprint hits came after a sprint reset, and a dot, green or red, for the last one. */
    static Hud.Block wtap() {
        int good = Combat.wtapGood, all = Combat.wtapAll;
        boolean ok = Combat.wtapOk;
        long since = System.currentTimeMillis() - Combat.wtapAt;
        if (Hud.editing && all == 0) { good = 4; all = 5; ok = true; since = 200; }
        final boolean any = all > 0, last = ok;
        final String pct = any ? String.valueOf(Math.round(100f * good / all)) : "-", rest = any ? "%  " + good + "/" + all : "";
        final float age = since / 1000f;
        int w = 2 * Hud.PAD + Draw.width("W-Tap ") + Draw.width(pct) + Draw.width(rest) + 8;
        return new Hud.Block() {
            public float w() { return w; }
            public float h() { return Hud.LINE; }
            public void draw(GuiGraphicsExtractor g, float w, float h) {
                float x = Hud.PAD;
                Draw.text(g, "W-Tap ", x, 3, Hud.dim());
                x += Draw.width("W-Tap ");
                Draw.roll(g, "wtap", pct, x, 3, Hud.textColor());
                Draw.text(g, rest, x + Draw.width(pct), 3, Hud.dim());
                float cx = w - Hud.PAD - 2.5f, cy = h / 2;
                Draw.bar(g, cx - 1.25f, cy - 1.25f, 2.5f, 2.5f, 0x40FFFFFF);
                float show = any ? 1f - Anim.clamp((age - 0.7f) / 0.5f) : 0f;
                if (show <= 0f) return;
                float size = 2.5f + 2.5f * Anim.spring(age);
                int col = last ? 0xFF4ADE80 : 0xFFFF5A5A;
                Draw.bar(g, cx - size / 2 - 1.5f, cy - size / 2 - 1.5f, size + 3, size + 3, Anim.color(show * 0.25f, col));
                Draw.bar(g, cx - size / 2, cy - size / 2, size, size, Anim.color(show, col));
            }
        };
    }

    /** The resource packs you have on, top first. */
    static Hud.Block packs(Minecraft mc) {
        List<String> ls = new ArrayList<>();
        List<Pack> on = new ArrayList<>(mc.getResourcePackRepository().getSelectedPacks());
        for (int i = on.size() - 1; i >= 0; i--) {
            Pack p = on.get(i);
            String id = p.getId();
            if (id.equals("vanilla") || id.equals("xenion-client") || id.startsWith("fabric") || id.equals("mod_resources") || id.equals("server")) continue;
            String t = p.getTitle().getString();
            if (t.length() > 28) t = t.substring(0, 27) + "…";
            ls.add(t);
            if (ls.size() >= 6) break;
        }
        final boolean none = ls.isEmpty();
        if (none) ls.add("No resource packs");
        float wide = Draw.width("RESOURCE PACKS") * 0.7f;
        for (String s : ls) wide = Math.max(wide, Draw.width(s) + (none ? 0 : 6));
        final float w = wide + 2 * Hud.PAD - 1;
        return new Hud.Block() {
            public float w() { return w; }
            public float h() { return 12 + ls.size() * 11 + 1; }
            public void draw(GuiGraphicsExtractor g, float w, float h) {
                Draw.small(g, "RESOURCE PACKS", Hud.PAD, 4, 0.7f, Hud.dim());
                for (int i = 0; i < ls.size(); i++) {
                    float y = 12 + i * 11;
                    if (!none) Draw.bar(g, Hud.PAD, y + 1, 1.6f, 6, i == 0 ? GlassTheme.mix(GlassTheme.accent(), 0xFFFFFFFF, 0.3f) : 0x50FFFFFF);
                    Draw.text(g, ls.get(i), Hud.PAD + (none ? 0 : 6), y, none ? Hud.dim() : Hud.textColor());
                }
            }
        };
    }
}
