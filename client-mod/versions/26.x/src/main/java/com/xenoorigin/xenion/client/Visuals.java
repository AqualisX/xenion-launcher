package com.xenoorigin.xenion.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.phys.BlockHitResult;

/** Crosshair, block outline and time changer values, shared by the mixins. */
public final class Visuals {
    /** The world's real time of day, before Time changer replaced it. */
    public static volatile long realDayTime = -1;

    private Visuals() {}

    public static long realDayTime(Minecraft mc) {
        return realDayTime >= 0 ? realDayTime : mc.level.getDefaultClockTime();
    }

    private static long fixedDayTime() {
        switch (AqualisConfig.str("time_of_day", "day")) {
            case "sunrise": return 23500;
            case "sunset": return 12500;
            case "night": return 18000;
            default: return 6000;
        }
    }

    private static double shownTime = -1;
    private static long timeNs;

    /** Time changer: the world time to show. The sun glides to the time you pick, and back when you turn it off. */
    public static synchronized long time(long real) {
        boolean on = AqualisConfig.on("time_changer");
        if (!on && shownTime < 0) return real;
        long now = System.nanoTime(), day = Math.floorMod(real, 24000L);
        float dt = Math.min(0.1f, (now - timeNs) / 1e9f);
        timeNs = now;
        long target = on ? fixedDayTime() : day;
        if (shownTime < 0) shownTime = day;
        double d = ((target - shownTime) % 24000 + 36000) % 24000 - 12000; // the short way round
        shownTime = Anim.still() || Math.abs(d) < 15 ? target : (shownTime + d * (1 - Math.exp(-dt * 3.2)) + 24000) % 24000;
        long out = (real - day) + Math.round(shownTime);
        if (!on && shownTime == target) shownTime = -1;
        return out;
    }

    private static final float[] weather = {-1f, -1f};
    private static final long[] weatherNs = new long[2];

    /** Weather changer: rain (0) or thunder (1) as shown, easing in and out instead of switching. */
    public static synchronized float weather(int which, float real) {
        boolean on = AqualisConfig.on("clear_weather");
        if (!on && weather[which] < 0) return real;
        long now = System.nanoTime();
        float dt = Math.min(0.1f, (now - weatherNs[which]) / 1e9f);
        weatherNs[which] = now;
        String mode = AqualisConfig.str("weather_mode", "clear");
        float target = !on ? real : mode.equals("thunder") || (which == 0 && mode.equals("rain")) ? 1f : 0f;
        float v = weather[which] < 0 ? real : weather[which];
        v = Anim.still() || Math.abs(target - v) < 0.01f ? target : v + (target - v) * (1f - (float) Math.exp(-dt * 2.5));
        weather[which] = !on && v == target ? -1f : v;
        return v;
    }

    private static long lookedAt = Long.MIN_VALUE, lookedSince;

    /** The outline brightens softly each time you look at another block. */
    public static int outlineColor() {
        if (Minecraft.getInstance().hitResult instanceof BlockHitResult hit) {
            long at = hit.getBlockPos().asLong();
            if (at != lookedAt) { lookedAt = at; lookedSince = System.currentTimeMillis(); }
        }
        float in = Anim.still() ? 1f : Anim.easeOut((System.currentTimeMillis() - lookedSince) / 160f);
        return Anim.color(0.35f + 0.65f * in, outline());
    }

    private static int outline() {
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

    /** Draws the custom crosshair in the middle of the screen (first person only): it kicks when you hit. */
    public static void crosshair(GuiGraphicsExtractor g) {
        Minecraft mc = Minecraft.getInstance();
        if (!mc.options.getCameraType().isFirstPerson() || mc.gui.hud.isHidden()) return;
        int c = crosshairColor(), o = 0x80000000;
        float x = g.guiWidth() / 2 + 0.5f, y = g.guiHeight() / 2 + 0.5f;
        float kick = Anim.still() ? 0f : 1f - Anim.easeOut((System.currentTimeMillis() - Cps.lastLeft) / 220f);
        g.pose().pushMatrix();
        g.pose().translate(x, y);
        g.pose().scale(1f + 0.22f * kick, 1f + 0.22f * kick);
        switch (AqualisConfig.str("crosshair_style", "plus")) {
            case "dot":
                Draw.bar(g, -2.2f, -2.2f, 4.4f, 4.4f, o);
                Draw.bar(g, -1.4f, -1.4f, 2.8f, 2.8f, c);
                break;
            case "cross":
                for (int i = 0; i < 4; i++) {
                    g.pose().pushMatrix();
                    g.pose().rotate((float) (Math.PI / 4 + i * Math.PI / 2));
                    Draw.bar(g, 1.6f, -0.95f, 5.4f, 1.9f, o);
                    Draw.bar(g, 2f, -0.55f, 4.6f, 1.1f, c);
                    g.pose().popMatrix();
                }
                break;
            case "circle":
                Draw.mark(g, "ring", 0, 0, 12.4f, o);
                Draw.mark(g, "ring", 0, 0, 11.4f, c);
                Draw.bar(g, -0.8f, -0.8f, 1.6f, 1.6f, c);
                break;
            default: // plus: sharp, on whole pixels
                g.pose().translate(-0.5f, -0.5f);
                g.fill(-5, -1, 6, 2, o);
                g.fill(-1, -5, 2, -1, o);
                g.fill(-1, 2, 2, 6, o);
                g.fill(-4, 0, 5, 1, c);
                g.fill(0, -4, 1, 0, c);
                g.fill(0, 1, 1, 5, c);
                break;
        }
        g.pose().popMatrix();
        cooldown(g, mc, x, y, c);
    }

    /** How ready your next hit is: a thin line under the crosshair that fills and then fades away. */
    private static void cooldown(GuiGraphicsExtractor g, Minecraft mc, float x, float y, int c) {
        if (mc.player == null || mc.options.attackIndicator().get() != net.minecraft.client.AttackIndicatorStatus.CROSSHAIR) return;
        float ready = mc.player.getAttackStrengthScale(0f);
        float show = Anim.to("crosshair.ready", ready < 1f ? 1f : 0f, ready < 1f ? 26f : 9f);
        if (show < 0.02f) return;
        float fill = Anim.to("crosshair.fill", ready, 30f);
        Draw.bar(g, x - 8, y + 9, 16, 1.8f, Anim.color(show, 0x73000000));
        Draw.bar(g, x - 8, y + 9, Math.max(1.8f, 16 * fill), 1.8f, Anim.color(show, c));
    }
}
