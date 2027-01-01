package com.xenoorigin.xenion.client;

import com.mojang.blaze3d.platform.Window;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.Screen;

/**
 * Bigger GUI: on a phone Minecraft stops the GUI scale where a 320 x 240 menu still fits, and a
 * lower resolution makes that limit smaller still. While playing (no menu, or only chat) the HUD
 * may go one or two steps past it, as long as 260 x 170 GUI pixels still fit. Menus keep
 * Minecraft's own limit so nothing in them is cut off.
 */
public final class BigGui {
    private static final int MIN_W = 260, MIN_H = 170;
    private static Screen next;
    private static boolean switching;

    private BigGui() { }

    /** Called with the scale Minecraft picked; returns the scale to use. */
    public static int adjust(Window w, int picked) {
        if (!AqualisConfig.on("bigger_gui")) return picked;
        Screen s = switching ? next : Compat.screen(Minecraft.getInstance());
        if (s != null && !(s instanceof ChatScreen)) return picked;
        int want = picked + Math.max(1, Math.min(2, AqualisConfig.num("gui_boost", 1)));
        int scale = 1;
        while (scale < want && w.getWidth() / (scale + 1) >= MIN_W && w.getHeight() / (scale + 1) >= MIN_H) scale++;
        return Math.max(picked, scale);
    }

    /** Before a menu opens or closes: switch the scale so the new screen is laid out at its own size. */
    public static void beforeScreen(Screen target) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.options == null || mc.getWindow() == null) return;
        Window w = mc.getWindow();
        switching = true;
        next = target;
        try {
            int s = w.calculateScale(mc.options.guiScale().get(), mc.isEnforceUnicode());
            if (s != w.getGuiScale()) w.setGuiScale(s);
        } finally {
            switching = false;
            next = null;
        }
    }

    /** The option changed while playing. */
    public static void refresh() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.options != null && mc.getWindow() != null) mc.resizeGui();
    }
}
