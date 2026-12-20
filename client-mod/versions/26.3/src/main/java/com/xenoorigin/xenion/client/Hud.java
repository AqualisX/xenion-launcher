package com.xenoorigin.xenion.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.core.BlockPos;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffectUtil;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Aqualis HUD: each tool is a block the player can move and resize in the launcher's HUD editor.
 * A block without a saved place stacks down the top-left corner. Places are "x,y,scale" with x and y
 * as fractions of the screen, so they fit any screen size and GUI scale.
 */
public final class Hud {
    /** The launcher's HUD editor is open: draw every tool (with sample text when empty) and report where. */
    public static volatile boolean editing;

    static final String[] ORDER = {"fps", "ping", "cps", "coords", "direction", "biome", "speed", "clock", "day",
            "session", "potions", "items", "armor", "keystrokes", "lyrics",
            "combo", "reach", "wtap", "target_hud", "pack_display", "music_hud"};

    private static final int ON_BG = 0xD9FFFFFF, ON_TEXT = 0xFF0B1220;
    private static long lastReport = 0, sessionStart = 0;
    private static boolean inWorld = false;

    private Hud() {}

    /** One drawn tool: its size in GUI pixels at scale 1 and how to draw it at 0,0. */
    interface Block { int w(); int h(); void draw(GuiGraphicsExtractor g); }

    public static void render(GuiGraphicsExtractor g) {
        Minecraft mc = Minecraft.getInstance();
        Tweaks.ensureApplied();
        boolean world = mc.player != null && mc.level != null;
        if (world && !inWorld) sessionStart = System.currentTimeMillis();
        inWorld = world;
        if (!world || mc.gui.hud.isHidden() || mc.getDebugOverlay().showDebugScreen()) return;

        int sw = g.guiWidth(), sh = g.guiHeight();
        float autoY = 4;
        StringBuilder report = editing ? new StringBuilder("hud") : null;
        for (String key : ORDER) {
            if (!AqualisConfig.on(key)) continue;
            Block b = build(key, mc);
            if (b == null) continue;
            float[] place = place(key);
            float s = (place == null ? 1f : place[2]) * Music.pulse(key);
            float w = b.w() * s, h = b.h() * s;
            float x, y;
            if (place == null) { x = 4; y = autoY; autoY += h + 3; }
            else { x = place[0] * sw; y = place[1] * sh; }
            x = Math.max(0, Math.min(sw - w, x));
            y = Math.max(0, Math.min(sh - h, y));
            g.pose().pushMatrix();
            g.pose().translate(x, y);
            g.pose().scale(s, s);
            b.draw(g);
            g.pose().popMatrix();
            if (report != null) report.append(' ').append(key).append(',').append(f(x / sw)).append(',').append(f(y / sh))
                    .append(',').append(f(w / sw)).append(',').append(f(h / sh)).append(',').append(f(s));
        }
        long now = System.currentTimeMillis();
        if (report != null && now - lastReport > 200) { lastReport = now; FpsMeter.send(report.toString()); }
    }

    private static String f(float v) { return String.format(Locale.US, "%.4f", v); }

    /** Saved place "x,y,scale", or null for the automatic stack. */
    private static float[] place(String key) {
        String v = AqualisConfig.str("hud." + key, "");
        String[] p = v.split(",");
        if (p.length != 3) return null;
        try {
            float x = Float.parseFloat(p[0]), y = Float.parseFloat(p[1]), s = Float.parseFloat(p[2]);
            if (Float.isNaN(x) || Float.isNaN(y) || Float.isNaN(s)) return null;
            return new float[]{Math.max(0, Math.min(1, x)), Math.max(0, Math.min(1, y)), Math.max(0.5f, Math.min(3f, s))};
        } catch (NumberFormatException e) { return null; }
    }

    // ---------------------------------------------------------------- look

    static int textColor() {
        switch (AqualisConfig.str("hud_color", "white")) {
            case "aqua": return 0xFF7FD4FF;
            case "blue": return 0xFF5AA8FF;
            case "green": return 0xFF4ADE80;
            case "yellow": return 0xFFFACC15;
            case "pink": return 0xFFF472B6;
            default: return 0xFFFFFFFF;
        }
    }

    static int dim() { return (textColor() & 0x00FFFFFF) | 0xB0000000; }
    static boolean box() { return "box".equals(AqualisConfig.str("hud_style", "box")); }
    static boolean shadow() { return "shadow".equals(AqualisConfig.str("hud_style", "box")); }
    static int bg() { return box() ? 0x66000000 : 0; }

    // ---------------------------------------------------------------- blocks

    private static Block build(String key, Minecraft mc) {
        switch (key) {
            case "fps": return text(mc.font, mc.getFps() + " FPS");
            case "ping": return text(mc.font, ping(mc));
            case "cps": return text(mc.font, "CPS " + Cps.leftCps() + " | " + Cps.rightCps());
            case "coords": return text(mc.font, String.format(Locale.US, "XYZ %d %d %d",
                    (int) Math.floor(mc.player.getX()), (int) Math.floor(mc.player.getY()), (int) Math.floor(mc.player.getZ())));
            case "direction": return text(mc.font, direction(mc.player.getYRot()));
            case "biome": return text(mc.font, "Biome " + biome(mc));
            case "speed": {
                double v = Math.hypot(mc.player.getDeltaMovement().x, mc.player.getDeltaMovement().z) * 20;
                return text(mc.font, String.format(Locale.US, "%.1f m/s", v));
            }
            case "clock": { LocalTime t = LocalTime.now(); return text(mc.font, String.format(Locale.US, "%02d:%02d", t.getHour(), t.getMinute())); }
            case "day": return text(mc.font, "Day " + (Visuals.realDayTime(mc) / 24000L));
            case "session": {
                long s = (System.currentTimeMillis() - sessionStart) / 1000;
                return text(mc.font, s >= 3600 ? String.format(Locale.US, "Session %d:%02d:%02d", s / 3600, s / 60 % 60, s % 60)
                        : String.format(Locale.US, "Session %d:%02d", s / 60, s % 60));
            }
            case "potions": return potions(mc);
            case "items": return items(mc);
            case "armor": return armor(mc);
            case "keystrokes": return keystrokes(mc);
            case "lyrics": return lyrics(mc);
            case "combo": return PvpHud.combo(mc);
            case "reach": return PvpHud.reach(mc);
            case "wtap": return PvpHud.wtap(mc);
            case "target_hud": return PvpHud.target(mc);
            case "pack_display": return PvpHud.packs(mc);
            case "music_hud": return Music.bars(mc);
            default: return null;
        }
    }

    static Block text(Font font, String s) { return lines(font, List.of(s)); }

    /** Song on the first line (dim, small), the current lyrics line under it. */
    private static Block lyrics(Minecraft mc) {
        String song, line;
        if (Lyrics.showing()) { song = Lyrics.song(); line = Lyrics.line(); }
        else if (editing) { song = "Song - Artist"; line = "Lyrics show here"; }
        else return null;
        Font font = mc.font;
        String top = song.isEmpty() ? "" : "\u266A " + song;
        int w = Math.max(font.width(line), (int) (font.width(top) * 0.75f)) + 6;
        int h = (top.isEmpty() ? 0 : 8) + font.lineHeight + 5;
        return new Block() {
            public int w() { return w; }
            public int h() { return h; }
            public void draw(GuiGraphicsExtractor g) {
                if (bg() != 0) g.fill(0, 0, w, h, bg());
                int y = 2;
                if (!top.isEmpty()) {
                    g.pose().pushMatrix(); g.pose().translate(3, y); g.pose().scale(0.75f, 0.75f);
                    g.text(font, top, 0, 0, dim(), shadow());
                    g.pose().popMatrix();
                    y += 8;
                }
                g.text(font, line, 3, y + 1, textColor(), shadow());
            }
        };
    }

    static Block lines(Font font, List<String> ls) {
        int w = 0;
        for (String s : ls) w = Math.max(w, font.width(s));
        final int width = w + 4, height = ls.size() * (font.lineHeight + 2) + 1;
        return new Block() {
            public int w() { return width; }
            public int h() { return height; }
            public void draw(GuiGraphicsExtractor g) {
                if (bg() != 0) g.fill(0, 0, width, height, bg());
                int y = 2;
                for (String s : ls) { g.text(font, s, 2, y, textColor(), shadow()); y += font.lineHeight + 2; }
            }
        };
    }

    private static String ping(Minecraft mc) {
        if (mc.hasSingleplayerServer() || mc.getConnection() == null) return "Ping -";
        PlayerInfo info = mc.getConnection().getPlayerInfo(mc.player.getUUID());
        return info == null ? "Ping -" : "Ping " + info.getLatency() + " ms";
    }

    static String direction(float yaw) {
        float deg = ((yaw % 360) + 360) % 360; // 0 = south in Minecraft
        String[] names = {"S", "SW", "W", "NW", "N", "NE", "E", "SE"};
        int i = Math.round(deg / 45f) % 8;
        int heading = Math.round((deg + 180) % 360); // compass heading: 0 = north
        return "Facing " + names[i] + " " + heading + "°";
    }

    private static String biome(Minecraft mc) {
        BlockPos pos = mc.player.blockPosition();
        return mc.level.getBiome(pos).unwrapKey().map(k -> pretty(k.identifier().getPath())).orElse("?");
    }

    static String pretty(String id) {
        StringBuilder b = new StringBuilder();
        for (String w : id.split("_")) {
            if (w.isEmpty()) continue;
            if (b.length() > 0) b.append(' ');
            b.append(Character.toUpperCase(w.charAt(0))).append(w.substring(1));
        }
        return b.toString();
    }

    private static Block potions(Minecraft mc) {
        List<String> ls = new ArrayList<>();
        float tick = mc.level.tickRateManager().tickrate();
        for (MobEffectInstance e : mc.player.getActiveEffects()) {
            if (!e.showIcon()) continue; // as the game itself does: effects given without particles still count
            String name = e.getEffect().value().getDisplayName().getString();
            int lvl = e.getAmplifier() + 1;
            if (lvl > 1) name += " " + roman(lvl);
            ls.add(name + "  " + MobEffectUtil.formatDuration(e, 1.0f, tick).getString());
        }
        if (ls.isEmpty()) { if (!editing) return null; ls.add("Effects"); }
        return lines(mc.font, ls);
    }

    static String roman(int n) {
        String[] r = {"", "I", "II", "III", "IV", "V", "VI", "VII", "VIII", "IX", "X"};
        return n >= 0 && n < r.length ? r[n] : String.valueOf(n);
    }

    private static Block items(Minecraft mc) {
        int arrows = 0, blocks = 0;
        var inv = mc.player.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack s = inv.getItem(i);
            if (s.isEmpty()) continue;
            if (s.getItem() == Items.ARROW || s.getItem() == Items.SPECTRAL_ARROW || s.getItem() == Items.TIPPED_ARROW) arrows += s.getCount();
            else if (s.getItem() instanceof BlockItem) blocks += s.getCount();
        }
        return text(mc.font, "Arrows " + arrows + "  Blocks " + blocks);
    }

    private static Block armor(Minecraft mc) {
        EquipmentSlot[] slots = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET, EquipmentSlot.MAINHAND};
        List<ItemStack> stacks = new ArrayList<>();
        for (EquipmentSlot s : slots) { ItemStack st = mc.player.getItemBySlot(s); if (!st.isEmpty()) stacks.add(st); }
        if (stacks.isEmpty()) { if (!editing) return null; return text(mc.font, "Armor"); }
        Font font = mc.font;
        int tw = 0;
        for (ItemStack st : stacks) tw = Math.max(tw, font.width(label(st)));
        final int width = 20 + tw + 2, height = stacks.size() * 17 + 1;
        return new Block() {
            public int w() { return width; }
            public int h() { return height; }
            public void draw(GuiGraphicsExtractor g) {
                if (bg() != 0) g.fill(0, 0, width, height, bg());
                int y = 1;
                for (ItemStack st : stacks) {
                    g.item(st, 1, y);
                    g.text(font, label(st), 19, y + 4, color(st), shadow());
                    y += 17;
                }
            }
        };
    }

    private static String label(ItemStack st) {
        if (st.isDamageableItem()) return String.valueOf(st.getMaxDamage() - st.getDamageValue());
        return st.getCount() > 1 ? String.valueOf(st.getCount()) : "";
    }

    private static int color(ItemStack st) {
        if (!st.isDamageableItem() || st.getMaxDamage() <= 0) return textColor();
        float left = 1f - st.getDamageValue() / (float) st.getMaxDamage();
        return left < 0.15f ? 0xFFFF6B6B : left < 0.4f ? 0xFFFACC15 : textColor();
    }

    private static Block keystrokes(Minecraft mc) {
        Font font = mc.font;
        final int s = 18, gap = 2, full = 3 * s + 2 * gap;
        return new Block() {
            public int w() { return full; }
            public int h() { return 3 * (s + gap) + 10; }
            public void draw(GuiGraphicsExtractor g) {
                int y = 0;
                key(g, font, "W", mc.options.keyUp.isDown(), s + gap, y, s, s);
                y += s + gap;
                key(g, font, "A", mc.options.keyLeft.isDown(), 0, y, s, s);
                key(g, font, "S", mc.options.keyDown.isDown(), s + gap, y, s, s);
                key(g, font, "D", mc.options.keyRight.isDown(), 2 * (s + gap), y, s, s);
                y += s + gap;
                int half = (full - gap) / 2;
                key(g, font, "LMB", mc.options.keyAttack.isDown(), 0, y, half, s);
                key(g, font, "RMB", mc.options.keyUse.isDown(), half + gap, y, full - half - gap, s);
                y += s + gap;
                key(g, font, "———", mc.options.keyJump.isDown(), 0, y, full, 10);
            }
        };
    }

    private static void key(GuiGraphicsExtractor g, Font font, String label, boolean down, int x, int y, int w, int h) {
        g.fill(x, y, x + w, y + h, down ? ON_BG : 0x66000000);
        int tw = font.width(label);
        g.text(font, label, x + (w - tw) / 2, y + (h - font.lineHeight) / 2 + 1, down ? ON_TEXT : (h < 14 ? dim() : textColor()), false);
    }
}
