package com.xenoorigin.xenion.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.multiplayer.PlayerInfo;

import java.util.ArrayList;
import java.util.List;

/** Draws the HUD tools at the top left: FPS, ping, CPS, coordinates, then keystrokes. */
public final class Hud {
    private static final int BG = 0x66000000, TEXT = 0xFFFFFFFF, DIM = 0xFFB9C6DA, ON_BG = 0xD9FFFFFF, ON_TEXT = 0xFF0B1220;

    private Hud() {}

    public static void render(GuiGraphics g) {
        Minecraft mc = Minecraft.getInstance();
        Tweaks.ensureApplied();
        if (mc.options.hideGui || mc.player == null || mc.getDebugOverlay().showDebugScreen()) return;
        Font font = mc.font;
        List<String> lines = new ArrayList<>(4);
        if (AqualisConfig.fps) lines.add(mc.getFps() + " FPS");
        if (AqualisConfig.ping) lines.add(pingText(mc));
        if (AqualisConfig.cps) lines.add("CPS " + Cps.leftCps() + " | " + Cps.rightCps());
        if (AqualisConfig.coords) {
            lines.add(String.format("XYZ %.0f %.0f %.0f", Math.floor(mc.player.getX()), Math.floor(mc.player.getY()), Math.floor(mc.player.getZ())));
            String d = mc.player.getDirection().getName();
            lines.add("Facing " + Character.toUpperCase(d.charAt(0)) + d.substring(1));
        }
        int x = 4, y = 4;
        for (String s : lines) {
            int w = font.width(s);
            g.fill(x - 2, y - 2, x + w + 2, y + font.lineHeight, BG);
            g.drawString(font, s, x, y, TEXT, false);
            y += font.lineHeight + 3;
        }
        if (AqualisConfig.keystrokes) keystrokes(g, mc, font, x - 2, y + 2);
    }

    private static String pingText(Minecraft mc) {
        if (mc.hasSingleplayerServer() || mc.getConnection() == null) return "Ping -";
        PlayerInfo info = mc.getConnection().getPlayerInfo(mc.player.getUUID());
        return info == null ? "Ping -" : "Ping " + info.getLatency() + " ms";
    }

    private static void keystrokes(GuiGraphics g, Minecraft mc, Font font, int x, int y) {
        int s = 18, gap = 2;
        key(g, font, "W", mc.options.keyUp.isDown(), x + s + gap, y, s, s);
        y += s + gap;
        key(g, font, "A", mc.options.keyLeft.isDown(), x, y, s, s);
        key(g, font, "S", mc.options.keyDown.isDown(), x + s + gap, y, s, s);
        key(g, font, "D", mc.options.keyRight.isDown(), x + 2 * (s + gap), y, s, s);
        y += s + gap;
        int full = 3 * s + 2 * gap, half = (full - gap) / 2;
        key(g, font, "LMB", mc.options.keyAttack.isDown(), x, y, half, s);
        key(g, font, "RMB", mc.options.keyUse.isDown(), x + half + gap, y, full - half - gap, s);
        y += s + gap;
        key(g, font, "———", mc.options.keyJump.isDown(), x, y, full, 10);
    }

    private static void key(GuiGraphics g, Font font, String label, boolean down, int x, int y, int w, int h) {
        g.fill(x, y, x + w, y + h, down ? ON_BG : BG);
        int tw = font.width(label);
        g.drawString(font, label, x + (w - tw) / 2, y + (h - font.lineHeight) / 2 + 1, down ? ON_TEXT : (h < 14 ? DIM : TEXT), false);
    }
}
