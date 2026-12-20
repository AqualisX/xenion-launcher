package com.xenoorigin.xenion.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/** Crosshair, block outline and time changer values, shared by the mixins. */
public final class Visuals {
    /** The world's real time of day, before Time changer replaced it. */
    public static volatile long realDayTime = -1;

    private Visuals() {}

    public static long realDayTime(Minecraft mc) {
        return realDayTime >= 0 ? realDayTime : mc.level.getDefaultClockTime();
    }

    /** Time changer: the time to show, or -1 to leave it. */
    public static long fixedDayTime() {
        if (!AqualisConfig.on("time_changer")) return -1;
        switch (AqualisConfig.str("time_of_day", "day")) {
            case "sunrise": return 23500;
            case "sunset": return 12500;
            case "night": return 18000;
            default: return 6000;
        }
    }

    public static int outlineColor() {
        switch (AqualisConfig.str("outline_color", "aqua")) {
            case "white": return 0xE6FFFFFF;
            case "blue": return 0xE62E8BFF;
            case "green": return 0xE64ADE80;
            case "red": return 0xE6FF5A5A;
            case "yellow": return 0xE6FACC15;
            default: return 0xE67FD4FF;
        }
    }

    public static float outlineWidth(float vanilla) {
        switch (AqualisConfig.str("outline_width", "normal")) {
            case "thin": return vanilla;
            case "thick": return vanilla * 3f;
            default: return vanilla * 2f;
        }
    }

    static int crosshairColor() {
        switch (AqualisConfig.str("crosshair_color", "white")) {
            case "aqua": return 0xFF7FD4FF;
            case "green": return 0xFF4ADE80;
            case "red": return 0xFFFF5A5A;
            case "yellow": return 0xFFFACC15;
            case "pink": return 0xFFF472B6;
            default: return 0xFFFFFFFF;
        }
    }

    /** Draws the custom crosshair in the middle of the screen (first person only). */
    public static void crosshair(GuiGraphicsExtractor g) {
        Minecraft mc = Minecraft.getInstance();
        if (!mc.options.getCameraType().isFirstPerson() || mc.gui.hud.isHidden()) return;
        int cx = g.guiWidth() / 2, cy = g.guiHeight() / 2, c = crosshairColor(), o = 0x99000000;
        switch (AqualisConfig.str("crosshair_style", "plus")) {
            case "dot":
                g.fill(cx - 2, cy - 2, cx + 2, cy + 2, o);
                g.fill(cx - 1, cy - 1, cx + 1, cy + 1, c);
                break;
            case "cross":
                for (int i = -4; i <= 4; i++) { if (i == 0) continue; g.fill(cx + i, cy + i, cx + i + 1, cy + i + 1, c); g.fill(cx + i, cy - i, cx + i + 1, cy - i + 1, c); }
                break;
            case "circle": {
                int r = 4;
                for (int a = 0; a < 360; a += 12) {
                    double t = Math.toRadians(a);
                    int x = cx + (int) Math.round(Math.cos(t) * r), y = cy + (int) Math.round(Math.sin(t) * r);
                    g.fill(x, y, x + 1, y + 1, c);
                }
                g.fill(cx, cy, cx + 1, cy + 1, c);
                break;
            }
            default: // plus
                g.fill(cx - 5, cy - 1, cx + 6, cy + 2, o);
                g.fill(cx - 1, cy - 5, cx + 2, cy + 6, o);
                g.fill(cx - 4, cy, cx + 5, cy + 1, c);
                g.fill(cx, cy - 4, cx + 1, cy + 5, c);
                break;
        }
    }
}
