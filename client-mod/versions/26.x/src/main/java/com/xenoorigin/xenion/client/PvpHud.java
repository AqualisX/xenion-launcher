package com.xenoorigin.xenion.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.PlayerFaceExtractor;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** The HUD blocks of the PvP tools (combo, reach, W-tap, target) and the resource pack list. */
final class PvpHud {
    private PvpHud() {}

    private static float spring(float t) {
        if (t <= 0f) return 0f;
        if (t >= 0.35f) return 1f;
        float x = t / 0.35f;
        return 1f - (float) (Math.exp(-6 * x) * Math.cos(10 * x));
    }

    /** "COMBO" over a big number that pops when it goes up. */
    static Hud.Block combo(Minecraft mc) {
        int n = Combat.combo;
        if (Hud.editing && n == 0) n = 5;
        Font font = mc.font;
        String num = String.valueOf(n);
        final int count = n;
        float pop = spring((System.currentTimeMillis() - Combat.comboAt) / 1000f);
        int w = Math.max(font.width("COMBO") + 6, font.width(num) * 2 + 8), h = 28;
        return new Hud.Block() {
            public int w() { return w; }
            public int h() { return h; }
            public void draw(GuiGraphicsExtractor g) {
                if (Hud.bg() != 0) g.fill(0, 0, w, h, Hud.bg());
                g.pose().pushMatrix(); g.pose().translate(w / 2f, 2); g.pose().scale(0.75f, 0.75f);
                String label = "COMBO";
                g.text(font, label, -font.width(label) / 2, 0, Hud.dim(), Hud.shadow());
                g.pose().popMatrix();
                int col = count == 0 ? Hud.dim() : count >= 10 ? 0xFFFF5A5A : count >= 5 ? 0xFFFACC15 : Hud.textColor();
                float s = 2f * (count == 0 ? 1f : 0.8f + 0.2f * pop);
                g.pose().pushMatrix(); g.pose().translate(w / 2f, 18); g.pose().scale(s, s);
                g.text(font, num, -font.width(num) / 2, -4, col, Hud.shadow());
                g.pose().popMatrix();
            }
        };
    }

    /** "Reach 2.87 m" for your last landed hit; dims after a few seconds. */
    static Hud.Block reach(Minecraft mc) {
        double r = Combat.reach;
        if (r < 0 && Hud.editing) r = 2.87;
        String text = r < 0 ? "Reach -" : String.format(Locale.US, "Reach %.2f m", r);
        return Hud.text(mc.font, text);
    }

    /** W-tap: how many of your sprint hits came after a sprint reset, and a tick or cross for the last one. */
    static Hud.Block wtap(Minecraft mc) {
        int good = Combat.wtapGood, all = Combat.wtapAll;
        boolean ok = Combat.wtapOk;
        long since = System.currentTimeMillis() - Combat.wtapAt;
        if (Hud.editing && all == 0) { good = 4; all = 5; ok = true; since = 0; }
        Font font = mc.font;
        String text = all == 0 ? "W-Tap -" : "W-Tap " + Math.round(100f * good / all) + "%  " + good + "/" + all;
        boolean flash = all > 0 && since < 700;
        final boolean last = ok;
        int w = font.width(text) + 16, h = font.lineHeight + 3;
        return new Hud.Block() {
            public int w() { return w; }
            public int h() { return h; }
            public void draw(GuiGraphicsExtractor g) {
                if (Hud.bg() != 0) g.fill(0, 0, w, h, Hud.bg());
                g.text(font, text, 2, 2, Hud.textColor(), Hud.shadow());
                if (flash) {
                    int c = last ? 0xFF4ADE80 : 0xFFFF5A5A;
                    g.text(font, last ? "✔" : "✖", w - 10, 2, c, Hud.shadow());
                }
            }
        };
    }

    /** Who you're fighting: face, name, health bar, armor and distance. */
    static Hud.Block target(Minecraft mc) {
        LivingEntity t = Combat.target();
        if (t == null && Hud.editing) t = mc.player;
        if (t == null) return null;
        final LivingEntity e = t;
        Font font = mc.font;
        String name = e.getDisplayName() == null ? "?" : e.getDisplayName().getString();
        if (name.length() > 18) name = name.substring(0, 17) + "…";
        final String nm = name;
        float hp = Math.max(0f, e.getHealth()), max = Math.max(1f, e.getMaxHealth()), abs = e.getAbsorptionAmount();
        String hpText = String.format(Locale.US, "%.1f ❤", (hp + abs) / 2f);
        double dist = mc.player == null || e == mc.player ? 0 : mc.player.distanceTo(e);
        String dText = String.format(Locale.US, "%.1f m", dist);
        List<ItemStack> gear = new ArrayList<>();
        for (EquipmentSlot s : new EquipmentSlot[]{EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET, EquipmentSlot.MAINHAND}) {
            ItemStack st = e.getItemBySlot(s);
            if (!st.isEmpty()) gear.add(st);
        }
        boolean face = e instanceof AbstractClientPlayer;
        int left = face ? 30 : 4;
        int w = Math.max(124, left + Math.max(font.width(nm) + 4 + font.width(dText), 90) + 4), h = 40;
        return new Hud.Block() {
            public int w() { return w; }
            public int h() { return h; }
            public void draw(GuiGraphicsExtractor g) {
                g.fill(0, 0, w, h, Hud.bg() != 0 ? Hud.bg() : 0x40000000);
                if (face) PlayerFaceExtractor.extractRenderState(g, ((AbstractClientPlayer) e).getSkin(), 4, 4, 22);
                g.text(font, nm, left, 4, Hud.textColor(), Hud.shadow());
                g.text(font, dText, w - 4 - font.width(dText), 4, Hud.dim(), Hud.shadow());
                // health bar: red to green, absorption in gold on top
                int bx = left, by = 15, bw = w - left - 4, bh = 5;
                g.fill(bx, by, bx + bw, by + bh, 0xFF2A2A2A);
                float f = Math.min(1f, hp / max);
                int col = f > 0.6f ? 0xFF4ADE80 : f > 0.3f ? 0xFFFACC15 : 0xFFFF5A5A;
                g.fill(bx, by, bx + Math.round(bw * f), by + bh, col);
                if (abs > 0) g.fill(bx, by, bx + Math.round(bw * Math.min(1f, abs / max)), by + 2, 0xFFFFC94A);
                g.pose().pushMatrix(); g.pose().translate(bx, by + 8); g.pose().scale(0.75f, 0.75f);
                g.text(font, hpText, 0, 0, Hud.textColor(), Hud.shadow());
                g.pose().popMatrix();
                int ix = w - 4 - gear.size() * 13;
                for (ItemStack st : gear) {
                    g.pose().pushMatrix(); g.pose().translate(ix, by + 7); g.pose().scale(0.75f, 0.75f);
                    g.item(st, 0, 0);
                    g.pose().popMatrix();
                    ix += 13;
                }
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
        if (ls.isEmpty()) ls.add("No resource packs");
        ls.add(0, "Packs");
        Font font = mc.font;
        Hud.Block inner = Hud.lines(font, ls.subList(1, ls.size()));
        int w = Math.max(inner.w(), font.width("Packs") + 4), h = inner.h() + 9;
        return new Hud.Block() {
            public int w() { return w; }
            public int h() { return h; }
            public void draw(GuiGraphicsExtractor g) {
                if (Hud.bg() != 0) g.fill(0, 0, w, 9, Hud.bg());
                g.pose().pushMatrix(); g.pose().translate(2, 2); g.pose().scale(0.75f, 0.75f);
                g.text(font, "RESOURCE PACKS", 0, 0, Hud.dim(), Hud.shadow());
                g.pose().popMatrix();
                g.pose().pushMatrix(); g.pose().translate(0, 9);
                inner.draw(g);
                g.pose().popMatrix();
            }
        };
    }
}
