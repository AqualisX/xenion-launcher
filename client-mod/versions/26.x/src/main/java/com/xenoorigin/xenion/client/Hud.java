package com.xenoorigin.xenion.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffectUtil;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.time.LocalTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Fenix HUD: each tool is a block the player can move and resize in the launcher's HUD editor.
 * A block without a saved place stacks down the top-left corner. Places are "x,y,scale" with x and y
 * as fractions of the screen, so they fit any screen size and GUI scale.
 */
public final class Hud {
    /** The launcher's HUD editor is open: draw every tool (with sample text when empty) and report where. */
    public static volatile boolean editing;

    static final String[] ORDER = {"fps", "ping", "cps", "coords", "direction", "biome", "speed", "clock", "day",
            "session", "potions", "items", "armor", "keystrokes", "lyrics",
            "combo", "reach", "wtap", "pack_display", "music_hud"};

    private static final int ON_TEXT = 0xFF0B1220;
    private static long lastReport = 0, sessionStart = 0;
    private static boolean inWorld = false;

    private Hud() {}

    /** One drawn tool: the size it wants in GUI pixels at scale 1, and how to draw it at 0,0. */
    interface Block {
        float w();
        float h();
        /** On the dark plate every block shares; keystrokes bring their own. */
        default boolean plate() { return true; }
        /** {@code w} and {@code h} are the size right now, on the way to the one it wants. */
        void draw(GuiGraphicsExtractor g, float w, float h);
    }

    /** A tool on the screen: it fades in, glides to its size and place, and fades out after it is turned off. */
    private static final class Live { Block block; float show, w, h, y; }
    private static final Map<String, Live> live = new HashMap<>();

    public static void render(GuiGraphicsExtractor g) {
        Minecraft mc = Minecraft.getInstance();
        Anim.frame();
        Tweaks.ensureApplied();
        Tweaks.frame();
        Freelook.frame();
        boolean world = mc.player != null && mc.level != null;
        if (world && !inWorld) sessionStart = System.currentTimeMillis();
        if (!world && inWorld) { live.clear(); Anim.clear(); }
        inWorld = world;
        if (!world || mc.gui.hud.isHidden() || mc.getDebugOverlay().showDebugScreen()) return;

        int sw = g.guiWidth(), sh = g.guiHeight();
        float autoY = 4;
        StringBuilder report = editing ? new StringBuilder("hud") : null;
        for (String key : ORDER) {
            Block b = AqualisConfig.on(key) ? build(key, mc) : null;
            Live l = live.get(key);
            if (b == null && l == null) continue;
            float[] place = place(key);
            if (l == null) {
                live.put(key, l = new Live());
                l.w = b.w(); l.h = b.h(); l.y = autoY;
            }
            boolean wanted = b != null;
            if (wanted) l.block = b; else b = l.block;
            l.show = editing || Anim.still() ? (wanted ? 1f : 0f) : Anim.clamp(l.show + (wanted ? 1f : -1f) * Anim.dt / 0.2f);
            if (!wanted && l.show <= 0f) { live.remove(key); continue; }
            l.w = editing ? b.w() : Anim.step(l.w, b.w(), 20f);
            l.h = editing ? b.h() : Anim.step(l.h, b.h(), 16f);

            float s = (place == null ? 1f : place[2]) * Music.pulse(key);
            float w = l.w * s, h = l.h * s;
            float x, y;
            if (place == null) {
                l.y = editing ? autoY : Anim.step(l.y, autoY, 16f);
                x = 4; y = l.y;
                if (wanted) autoY += b.h() * s + 3;
            } else { x = place[0] * sw; y = place[1] * sh; l.y = y; }
            x = Math.max(0, Math.min(sw - w, x));
            y = Math.max(0, Math.min(sh - h, y));
            float e = Anim.easeOut(l.show), grow = 0.92f + 0.08f * e;
            Draw.alpha = e;
            g.pose().pushMatrix();
            g.pose().translate(x + w * (1 - grow) / 2, y + h * (1 - grow) / 2);
            g.pose().scale(s * grow, s * grow);
            if (b.plate()) Draw.plate(g, l.w, l.h);
            b.draw(g, l.w, l.h);
            g.pose().popMatrix();
            Draw.alpha = 1f;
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

    // ---------------------------------------------------------------- blocks

    private static Block build(String key, Minecraft mc) {
        switch (key) {
            case "fps": return tile(roll("fps", String.valueOf(mc.getFps())), dim(" FPS"));
            case "ping": return ping(mc);
            case "cps": return tile(dim("CPS "), roll("cps.l", String.valueOf(Cps.leftCps())), dim(" | "), roll("cps.r", String.valueOf(Cps.rightCps())));
            case "coords": {
                BlockPos p = mc.player.blockPosition();
                return tile(dim("X "), roll("at.x", String.valueOf(p.getX())), dim("  Y "), roll("at.y", String.valueOf(p.getY())), dim("  Z "), roll("at.z", String.valueOf(p.getZ())));
            }
            case "direction": return compass(mc);
            case "biome": return tile(dim("Biome "), roll("biome", biome(mc)));
            case "speed": {
                double v = Math.hypot(mc.player.getDeltaMovement().x, mc.player.getDeltaMovement().z) * 20;
                return tile(value(String.format(Locale.US, "%.1f", Anim.to("speed", (float) v, 7f))), dim(" m/s"));
            }
            case "clock": { LocalTime t = LocalTime.now(); return tile(roll("clock", String.format(Locale.US, "%02d:%02d", t.getHour(), t.getMinute()))); }
            case "day": return tile(dim("Day "), roll("day", String.valueOf(Visuals.realDayTime(mc) / 24000L)));
            case "session": {
                long s = (System.currentTimeMillis() - sessionStart) / 1000;
                return tile(dim("Session "), roll("session", s >= 3600 ? String.format(Locale.US, "%d:%02d:%02d", s / 3600, s / 60 % 60, s % 60)
                        : String.format(Locale.US, "%d:%02d", s / 60, s % 60)));
            }
            case "potions": return potions(mc);
            case "items": return items(mc);
            case "armor": return armor(mc);
            case "keystrokes": return keystrokes(mc);
            case "lyrics": return lyrics();
            case "combo": return PvpHud.combo();
            case "reach": return PvpHud.reach();
            case "wtap": return PvpHud.wtap();
            case "pack_display": return PvpHud.packs(mc);
            case "music_hud": return Music.bars();
            default: return null;
        }
    }

    /** A piece of a one-line block. {@code key} set: its digits roll when they change. */
    record Part(String text, boolean quiet, String key) {}
    static Part dim(String s) { return new Part(s, true, null); }
    static Part value(String s) { return new Part(s, false, null); }
    static Part roll(String key, String s) { return new Part(s, false, key); }

    static final int PAD = 5, LINE = 13;

    /** One line: names quiet, values bright. */
    static Block tile(Part... parts) {
        int w = 2 * PAD - 1;
        for (Part p : parts) w += Draw.width(p.text);
        final int width = w;
        return new Block() {
            public float w() { return width; }
            public float h() { return LINE; }
            public void draw(GuiGraphicsExtractor g, float w, float h) { parts(g, PAD, 3, parts); }
        };
    }

    static float parts(GuiGraphicsExtractor g, float x, float y, Part... parts) {
        for (Part p : parts) {
            int col = p.quiet ? dim() : textColor();
            if (p.key == null) Draw.text(g, p.text, x, y, col); else Draw.roll(g, p.key, p.text, x, y, col);
            x += Draw.width(p.text);
        }
        return x;
    }

    /** Song on the first line (quiet, small), the current lyrics line under it; a new line pushes the old one up. */
    private static Block lyrics() {
        String song, line;
        if (Lyrics.showing()) { song = Lyrics.song(); line = Lyrics.line(); }
        else if (editing) { song = "Song - Artist"; line = "Lyrics show here"; }
        else return null;
        String top = song.isEmpty() ? "" : "\u266A " + song;
        float w = Math.max(Draw.width(line), Draw.width(top) * 0.75f) + 2 * PAD;
        float h = (top.isEmpty() ? 0 : 9) + LINE;
        return new Block() {
            public float w() { return w; }
            public float h() { return h; }
            public void draw(GuiGraphicsExtractor g, float w, float h) {
                float y = 3;
                if (!top.isEmpty()) { Draw.small(g, top, PAD, y, 0.75f, dim()); y += 9; }
                Draw.roll(g, "lyrics", line, PAD, y, textColor());
            }
        };
    }

    /** Signal bars that fill and change colour with the delay, then the number. */
    private static Block ping(Minecraft mc) {
        PlayerInfo info = mc.hasSingleplayerServer() || mc.getConnection() == null ? null : mc.getConnection().getPlayerInfo(mc.player.getUUID());
        int ms = info == null ? -1 : info.getLatency();
        int level = ms < 0 ? 0 : ms <= 75 ? 4 : ms <= 150 ? 3 : ms <= 300 ? 2 : 1;
        String num = ms < 0 ? "-" : String.valueOf(ms), unit = ms < 0 ? "" : " ms";
        int label = Draw.width("Ping "), w = PAD + label + 14 + Draw.width(num) + Draw.width(unit) + PAD - 1;
        return new Block() {
            public float w() { return w; }
            public float h() { return LINE; }
            public void draw(GuiGraphicsExtractor g, float w, float h) {
                Draw.text(g, "Ping ", PAD, 3, dim());
                float shown = Anim.to("ping", level, 8f);
                int col = GlassTheme.mix(GlassTheme.mix(0xFFFF6B6B, 0xFFFACC15, Anim.clamp(shown - 1.5f)), 0xFF4ADE80, Anim.clamp(shown - 2.5f));
                for (int i = 0; i < 4; i++) {
                    float x = PAD + label + i * 2.8f, tall = 2f + i * 1.7f;
                    Draw.bar(g, x, 10 - tall, 1.9f, tall, 0x40FFFFFF);
                    Draw.bar(g, x, 10 - tall, 1.9f, tall, Anim.color(Anim.clamp(shown - i), col));
                }
                float x = PAD + label + 14;
                Draw.roll(g, "ping.ms", num, x, 3, textColor());
                Draw.text(g, unit, x + Draw.width(num), 3, dim());
            }
        };
    }

    /** A strip of the horizon that slides as you turn, with your heading under it. */
    private static Block compass(Minecraft mc) {
        float yaw = mc.player.getYRot();
        float heading = (((yaw + 180) % 360) + 360) % 360; // 0 = north
        return new Block() {
            public float w() { return 104; }
            public float h() { return 21; }
            public void draw(GuiGraphicsExtractor g, float w, float h) {
                for (int a = 0; a < 360; a += 15) {
                    float off = ((a - heading + 540) % 360) - 180;
                    float edge = Math.abs(off) / 84f;
                    if (edge >= 1f) continue;
                    float x = w / 2 + off * 0.58f, show = 1f - edge * edge;
                    if (a % 45 != 0) { Draw.bar(g, x - 0.4f, 5.7f, 0.9f, 3f, Anim.color(show * 0.45f, textColor())); continue; }
                    String n = POINTS[a / 45];
                    float size = a % 90 == 0 ? 1f : 0.7f;
                    int col = a == 0 ? 0xFFFF7A7E : a % 90 == 0 ? textColor() : dim();
                    Draw.small(g, n, x - Draw.width(n) * size / 2 + 0.5f, 7.2f - 3.5f * size, size, Anim.color(show, col));
                }
                Draw.bar(g, w / 2 - 3.5f, 0.9f, 7, 1.2f, GlassTheme.mix(GlassTheme.accent(), 0xFFFFFFFF, 0.3f));
                String deg = Math.round(heading) % 360 + "\u00B0";
                Draw.small(g, deg, w / 2 - Draw.width(deg) * 0.35f + 0.7f, 14, 0.7f, dim());
            }
        };
    }
    private static final String[] POINTS = {"N", "NE", "E", "SE", "S", "SW", "W", "NW"};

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

    private record Effect(String id, Identifier icon, String name, String time, float left, int color, boolean ending) {}
    /** The longest time seen for each effect, for how full its line is. */
    private static final Map<String, Integer> longest = new HashMap<>();

    /** Each effect with its picture, the time left and a line that runs out. */
    private static Block potions(Minecraft mc) {
        List<Effect> ls = new ArrayList<>();
        float tick = mc.level.tickRateManager().tickrate();
        List<MobEffectInstance> on = new ArrayList<>(mc.player.getActiveEffects());
        on.sort((a, b) -> Integer.compare(b.isInfiniteDuration() ? Integer.MAX_VALUE : b.getDuration(), a.isInfiniteDuration() ? Integer.MAX_VALUE : a.getDuration()));
        for (MobEffectInstance e : on) {
            if (!e.showIcon()) continue; // as the game itself does: effects given without particles still count
            String name = e.getEffect().value().getDisplayName().getString();
            int lvl = e.getAmplifier() + 1;
            if (lvl > 1) name += " " + roman(lvl);
            String id = e.getEffect().unwrapKey().map(k -> k.identifier().toString()).orElse(name);
            int left = e.getDuration();
            Integer most = longest.get(id);
            if (most == null || left > most) longest.put(id, most = left);
            ls.add(new Effect(id, net.minecraft.client.gui.Hud.getMobEffectSprite(e.getEffect()), name, MobEffectUtil.formatDuration(e, 1.0f, tick).getString(),
                    e.isInfiniteDuration() ? 1f : left / (float) Math.max(1, most), 0xFF000000 | e.getEffect().value().getColor(), !e.isInfiniteDuration() && left < 200));
        }
        longest.keySet().removeIf(id -> ls.stream().noneMatch(x -> x.id.equals(id)));
        if (ls.isEmpty()) { if (!editing) return null; return tile(value("Effects")); }
        int names = 0, times = 0;
        for (Effect e : ls) { names = Math.max(names, Draw.width(e.name)); times = Math.max(times, Draw.width(e.time)); }
        final int w = 20 + names + 10 + times + PAD - 1, rows = ls.size();
        return new Block() {
            public float w() { return w; }
            public float h() { return rows * 15 + 2; }
            public void draw(GuiGraphicsExtractor g, float w, float h) {
                float base = Draw.alpha;
                for (int i = 0; i < rows; i++) {
                    Effect e = ls.get(i);
                    float y = Anim.to("fx.y." + e.id, 2 + i * 15, 14f);
                    // the last ten seconds breathe instead of blinking
                    float breath = e.ending ? 0.62f + 0.38f * (float) Math.sin(System.currentTimeMillis() / 160.0) : 1f;
                    Draw.alpha = base * Math.max(0.25f, breath);
                    Draw.sprite(g, e.icon, 4, Math.round(y), 12, 12, 0xFFFFFFFF);
                    Draw.alpha = base;
                    Draw.text(g, e.name, 20, y + 1, textColor());
                    Draw.text(g, e.time, w - PAD + 1 - Draw.width(e.time), y + 1, e.ending ? 0xFFFF8A8A : dim());
                    Draw.meter(g, 20, y + 10.4f, w - 20 - PAD, 1.3f, Anim.to("fx.p." + e.id, e.left, 10f), GlassTheme.mix(e.color, 0xFFFFFFFF, 0.25f));
                }
            }
        };
    }

    static String roman(int n) {
        String[] r = {"", "I", "II", "III", "IV", "V", "VI", "VII", "VIII", "IX", "X"};
        return n >= 0 && n < r.length ? r[n] : String.valueOf(n);
    }

    /** Arrows and blocks as their own pictures with how many you carry. */
    private static Block items(Minecraft mc) {
        int arrows = 0, blocks = 0, most = 0;
        ItemStack block = new ItemStack(Items.COBBLESTONE), arrow = new ItemStack(Items.ARROW);
        var inv = mc.player.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack s = inv.getItem(i);
            if (s.isEmpty()) continue;
            if (s.getItem() == Items.ARROW || s.getItem() == Items.SPECTRAL_ARROW || s.getItem() == Items.TIPPED_ARROW) arrows += s.getCount();
            else if (s.getItem() instanceof BlockItem) { blocks += s.getCount(); if (s.getCount() > most) { most = s.getCount(); block = s; } }
        }
        final String a = String.valueOf(arrows), b = String.valueOf(blocks);
        final ItemStack shown = block;
        final int second = 16 + Draw.width(a) + 8, w = second + 13 + Draw.width(b) + PAD - 1;
        return new Block() {
            public float w() { return w; }
            public float h() { return 15; }
            public void draw(GuiGraphicsExtractor g, float w, float h) {
                Draw.item(g, arrow, 3, 2, 11);
                Draw.roll(g, "items.a", a, 16, 4, textColor());
                Draw.item(g, shown, second, 2, 11);
                Draw.roll(g, "items.b", b, second + 13, 4, textColor());
            }
        };
    }

    /** Your armour and what you hold: what is left as a number and a line that turns from green to red. */
    private static Block armor(Minecraft mc) {
        EquipmentSlot[] slots = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET, EquipmentSlot.MAINHAND};
        List<ItemStack> stacks = new ArrayList<>();
        for (EquipmentSlot s : slots) { ItemStack st = mc.player.getItemBySlot(s); if (!st.isEmpty()) stacks.add(st); }
        if (stacks.isEmpty()) { if (!editing) return null; return tile(value("Armor")); }
        int tw = 0;
        for (ItemStack st : stacks) tw = Math.max(tw, Math.max(Draw.width(label(st)), st.isDamageableItem() ? 24 : 0));
        final int width = 21 + tw + (tw == 0 ? 0 : PAD - 1), rows = stacks.size();
        return new Block() {
            public float w() { return width; }
            public float h() { return rows * 17 + 3; }
            public void draw(GuiGraphicsExtractor g, float w, float h) {
                for (int i = 0; i < rows; i++) {
                    ItemStack st = stacks.get(i);
                    float y = 2 + i * 17;
                    Draw.item(g, st, 2, y, 16);
                    if (!st.isDamageableItem()) { Draw.text(g, label(st), 21, y + 5, textColor()); continue; }
                    float left = Anim.to("gear." + i, 1f - st.getDamageValue() / (float) Math.max(1, st.getMaxDamage()), 10f);
                    Draw.roll(g, "gear.n" + i, label(st), 21, y + 2, left < 0.15f ? 0xFFFF8A8A : textColor());
                    Draw.meter(g, 21, y + 12, 24, 1.8f, left, wear(left));
                }
            }
        };
    }

    private static String label(ItemStack st) {
        if (st.isDamageableItem()) return String.valueOf(st.getMaxDamage() - st.getDamageValue());
        return st.getCount() > 1 ? String.valueOf(st.getCount()) : "";
    }

    /** Green when new, through gold, to red when nearly broken. */
    static int wear(float left) {
        return left > 0.5f ? GlassTheme.mix(0xFFFACC15, 0xFF4ADE80, (left - 0.5f) * 2) : GlassTheme.mix(0xFFFF5A5A, 0xFFFACC15, left * 2);
    }

    // ---- keystrokes: each key remembers how far down it is and when it was pressed

    private static final float[] press = new float[7];
    private static final boolean[] down = new boolean[7];
    private static final long[] pressedAt = new long[7];
    private static final int[] lastCps = new int[2];

    private static Block keystrokes(Minecraft mc) {
        final int s = 18, gap = 2, full = 3 * s + 2 * gap;
        return new Block() {
            public float w() { return full; }
            public float h() { return 3 * (s + gap) + 10; }
            public boolean plate() { return false; }
            public void draw(GuiGraphicsExtractor g, float w, float h) {
                int y = 0;
                key(g, 0, "W", mc.options.keyUp.isDown(), s + gap, y, s, s, -1);
                y += s + gap;
                key(g, 1, "A", mc.options.keyLeft.isDown(), 0, y, s, s, -1);
                key(g, 2, "S", mc.options.keyDown.isDown(), s + gap, y, s, s, -1);
                key(g, 3, "D", mc.options.keyRight.isDown(), 2 * (s + gap), y, s, s, -1);
                y += s + gap;
                int half = (full - gap) / 2;
                key(g, 4, "LMB", mc.options.keyAttack.isDown(), 0, y, half, s, Cps.leftCps());
                key(g, 5, "RMB", mc.options.keyUse.isDown(), half + gap, y, full - half - gap, s, Cps.rightCps());
                y += s + gap;
                key(g, 6, "", mc.options.keyJump.isDown(), 0, y, full, 10, -1);
            }
        };
    }

    /** One key: sinks and lights up as you press it, sends out a ring, and lets go softly. */
    private static void key(GuiGraphicsExtractor g, int i, String label, boolean on, int x, int y, int w, int h, int cps) {
        long now = System.currentTimeMillis();
        if (on && !down[i]) pressedAt[i] = now;
        down[i] = on;
        float p = press[i] = Anim.step(press[i], on ? 1f : 0f, on ? 34f : 11f);
        int bright = textColor();
        float ring = (now - pressedAt[i]) / 340f;
        g.pose().pushMatrix();
        g.pose().translate(x + w / 2f, y + h / 2f);
        if (ring < 1f && !Anim.still()) {
            float out = 3.2f * Anim.easeOut(ring);
            Draw.edge(g, -w / 2f - out, -h / 2f - out, w + 2 * out, h + 2 * out, 6, Anim.color((1f - ring) * 0.55f, bright));
        }
        float sink = 1f - 0.07f * p;
        g.pose().scale(sink, sink);
        g.pose().translate(-w / 2f, -h / 2f);
        Draw.round(g, 0, 1, w, h, 4, 0x24000000);
        Draw.round(g, 0, 0, w, h, 4, GlassTheme.mix(box() ? Draw.PLATE : 0x40090C12, (bright & 0xFFFFFF) | 0xE8000000, p));
        Draw.edge(g, 0, 0, w, h, 4, GlassTheme.mix(0x26FFFFFF, 0x66FFFFFF, p));
        int col = GlassTheme.mix(bright, ON_TEXT, p);
        if (label.isEmpty()) Draw.bar(g, w * 0.3f, h / 2f - 0.9f, w * 0.4f, 1.8f, col);
        else {
            // while you click, the name moves up to make room for how fast
            float c = cps < 0 ? 0f : Anim.to(i == 4 ? "ks.l" : "ks.r", cps > 0 ? 1f : 0f, 12f);
            Draw.text(g, label, (w - Draw.width(label) + 1) / 2f, (h - 7) / 2f - 3f * c, col, false);
            if (c > 0.02f) {
                if (cps > 0) lastCps[i - 4] = cps; // fades out on the last number, not on 0
                String n = lastCps[i - 4] + " CPS";
                g.pose().translate((w - Draw.width(n) * 0.6f) / 2f + 0.3f, h - 6.6f + 2f * (1f - c));
                g.pose().scale(0.6f, 0.6f);
                Draw.text(g, n, 0, 0, Anim.color(c * 0.8f, col), false);
            }
        }
        g.pose().popMatrix();
    }
}
