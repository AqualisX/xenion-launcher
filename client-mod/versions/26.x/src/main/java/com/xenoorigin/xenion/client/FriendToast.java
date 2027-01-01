package com.xenoorigin.xenion.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.PlayerFaceExtractor;
import net.minecraft.client.multiplayer.PlayerInfo;

import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/**
 * "Kim is online": a small Fenix panel at the top right for 3 seconds when a friend from your
 * Fenix account comes online (the launcher says so over the loopback command link: "friend Kim").
 * Also tells the launcher which server you're on ("where <token> <address>", loopback only); the
 * launcher turns it into "Singleplayer", the host name or "A private server" before anything leaves
 * the phone.
 */
public final class FriendToast {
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
        String rest = " is online";
        int nw = Glass.width(current, Glass.Weight.SEMIBOLD), w = 32 + nw + Glass.width(rest, Glass.Weight.REGULAR) + 10, h = 26;
        // slides in from the right, slides out at the end
        float in = Math.min(1f, age / (float) SLIDE_MS), out = Math.min(1f, (SHOW_MS - age) / (float) SLIDE_MS);
        float t = Math.min(in, out);
        float ease = 1f - (1f - t) * (1f - t);
        float from = g.guiWidth() - 6 - w * ease;
        int x = 0, y = 6;
        g.pose().pushMatrix();
        g.pose().translate(from, 0);
        Glass.box(g, x, y, w, h, 8, 0xE60A0E16);
        Glass.rim(g, x, y, w, h, 8, 0x26FFFFFF);
        PlayerInfo info = mc.getConnection() == null ? null : mc.getConnection().getPlayerInfo(current);
        if (info != null) PlayerFaceExtractor.extractRenderState(g, info.getSkin(), x + 8, y + 5, 16);
        else {
            // no face to show (they're on another server): a small person mark
            Glass.box(g, x + 8, y + 5, 16, 16, 4, 0xFF1C242C);
            Glass.box(g, x + 13, y + 7, 6, 6, 2, GlassTheme.accent());
            Glass.box(g, x + 11, y + 14, 10, 6, 2, GlassTheme.accent());
        }
        Glass.draw(g, current, x + 30, y + 9, 0xFFFFFFFF, Glass.Weight.SEMIBOLD);
        Glass.draw(g, rest, x + 30 + nw, y + 9, 0xFFA3AAB6, Glass.Weight.REGULAR);
        g.pose().popMatrix();
    }
}
