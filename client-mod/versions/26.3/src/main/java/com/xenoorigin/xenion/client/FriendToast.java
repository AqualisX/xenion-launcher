package com.xenoorigin.xenion.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.PlayerFaceExtractor;
import net.minecraft.client.multiplayer.PlayerInfo;

import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/**
 * "Kim is online": a small Aqualis panel at the top right for 3 seconds when a friend from your
 * Aqualis account comes online (the launcher says so over the loopback command link: "friend Kim").
 * Also tells the launcher which server you're on ("where <token> <address>", loopback only); the
 * launcher turns it into "Singleplayer", the host name or "A private server" before anything leaves
 * the phone.
 */
public final class FriendToast {
    private static final int ACCENT = 0xFF36C6FF;
    private static final long SHOW_MS = 3000, SLIDE_MS = 250, EVERY_MS = 10 * 60_000L;
    private static final ArrayDeque<String> queue = new ArrayDeque<>();
    private static final Map<String, Long> last = new HashMap<>();
    private static String current;
    private static long shownAt, lastWhere;

    private FriendToast() {}

    /** At most one note per friend every 10 minutes. */
    static synchronized boolean allow(String name, long now) {
        String k = name.toLowerCase(Locale.ROOT);
        Long t = last.get(k);
        if (t != null && now - t < EVERY_MS) return false;
        last.put(k, now);
        return true;
    }

    /** Called on the game thread by the command link. */
    public static synchronized void show(String name) {
        if (!name.matches("[A-Za-z0-9_]{3,16}") || !allow(name, System.currentTimeMillis())) return;
        if (queue.size() < 3) queue.add(name);
    }

    /** Every 15 seconds: the server you're on, for your friends list (only while the launcher is linked). */
    public static void tick() {
        long now = System.currentTimeMillis();
        if (now - lastWhere < 15000) return;
        lastWhere = now;
        if (!AqualisPause.linked()) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        var server = mc.getCurrentServer();
        String where = server == null || mc.hasSingleplayerServer() || server.ip == null ? "-" : server.ip.trim().replace(' ', '_');
        if (where.isEmpty() || where.length() > 255) where = "-";
        FpsMeter.send("where " + AqualisConfig.token + " " + where);
    }

    public static synchronized void render(GuiGraphicsExtractor g) {
        Minecraft mc = Minecraft.getInstance();
        long now = System.currentTimeMillis();
        if (current == null) {
            current = queue.poll();
            if (current == null) return;
            shownAt = now;
        }
        long age = now - shownAt;
        if (age > SHOW_MS) { current = null; return; }
        if (mc.gui.hud.isHidden()) return;
        Font font = mc.font;
        String rest = " is online";
        int w = 30 + font.width(current) + font.width(rest) + 8, h = 24;
        // slides in from the right, slides out at the end
        float in = Math.min(1f, age / (float) SLIDE_MS), out = Math.min(1f, (SHOW_MS - age) / (float) SLIDE_MS);
        float t = Math.min(in, out);
        float ease = 1f - (1f - t) * (1f - t);
        int x = g.guiWidth() - 6 - Math.round(w * ease), y = 6;
        g.fill(x, y, x + w, y + h, 0xE60B1220);
        g.fill(x, y, x + 2, y + h, ACCENT);
        PlayerInfo info = mc.getConnection() == null ? null : mc.getConnection().getPlayerInfo(current);
        if (info != null) PlayerFaceExtractor.extractRenderState(g, info.getSkin(), x + 7, y + 4, 16);
        else {
            // no face to show (they're on another server): a small person mark in the accent colour
            g.fill(x + 7, y + 4, x + 23, y + 20, 0xFF16233A);
            g.fill(x + 12, y + 6, x + 18, y + 12, ACCENT);
            g.fill(x + 10, y + 13, x + 20, y + 19, ACCENT);
        }
        g.text(font, current, x + 28, y + 8, 0xFFFFFFFF, false);
        g.text(font, rest, x + 28 + font.width(current), y + 8, 0xFF9DB0CC, false);
    }
}
