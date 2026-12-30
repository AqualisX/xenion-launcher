package com.xenoorigin.xenion.client;

import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.resources.Identifier;

import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

/**
 * What stands behind the game's main menu: your island from the launcher. The launcher writes the picture
 * (config/aqualis/menu.png) and where you stand in it (menu.txt) before the game starts. This class reads
 * them, makes the frosted copy for the glass, and knows how petals, leaves, snow and specks move. Nothing
 * is drawn here, so every game version shares it.
 */
public final class MenuScene {
    public static final Identifier PICTURE = Identifier.fromNamespaceAndPath("xenion-client", "menu/scene");
    /** The same picture, small and blurred: what shows through the glass. */
    public static final Identifier FROST = Identifier.fromNamespaceAndPath("xenion-client", "menu/frost");
    /** The frosted copy is this many pixels wide; it is drawn as large as the picture. */
    static final int FROST_W = 160;
    /** Bits in the air at once. */
    public static final int BITS = 44;

    public enum Drift { PETALS, LEAVES, SNOW, POLLEN }

    /** The picture's size, and where your feet and the top of your head are in it (0..1). */
    public record Look(float feetX, float feetY, float headY, Drift drift, boolean night, boolean still) {}

    private static boolean looked;
    private static Look look;
    private static int width, height, frostH;

    private MenuScene() {}

    /** The scene, or null when the launcher left none. Reads it the first time (render thread). */
    public static Look look() {
        if (!looked) { looked = true; load(); }
        return look;
    }

    public static int width() { return width; }
    public static int height() { return height; }
    public static int frostHeight() { return frostH; }

    private static void load() {
        try {
            Path dir = AqualisConfig.dir().resolve("aqualis"), png = dir.resolve("menu.png"), txt = dir.resolve("menu.txt");
            if (!Files.isRegularFile(png) || !Files.isRegularFile(txt) || Files.size(png) > 12_000_000 || Files.size(txt) > 4_000) return;
            Look l = parse(Files.readAllLines(txt));
            if (l == null) return;
            NativeImage img;
            try (InputStream in = Files.newInputStream(png)) { img = NativeImage.read(in); }
            int w = img.getWidth(), h = img.getHeight();
            if (w < 320 || h < 160 || w > 4096 || h > 4096) { img.close(); return; }
            int[] small = shrink(img::getPixel, w, h, FROST_W, FROST_W * h / w);
            int fh = FROST_W * h / w;
            for (int i = 0; i < 2; i++) small = blur(small, FROST_W, fh, 4);
            NativeImage frost = new NativeImage(FROST_W, fh, false);
            for (int y = 0; y < fh; y++) for (int x = 0; x < FROST_W; x++) frost.setPixel(x, y, small[y * FROST_W + x]);
            Compat.register(PICTURE, "Fenix menu", img, true);
            Compat.register(FROST, "Fenix menu glass", frost, true);
            width = w; height = h; frostH = fh; look = l;
        } catch (Exception | LinkageError e) {
            look = null;
        }
    }

    /** Reads menu.txt; null if it isn't one. */
    static Look parse(List<String> lines) {
        float fx = -1, fy = -1, head = -1;
        Drift drift = Drift.PETALS;
        boolean night = false, still = false;
        try {
            for (String line : lines) {
                int eq = line.indexOf('=');
                if (eq < 0) continue;
                String v = line.substring(eq + 1).trim();
                switch (line.substring(0, eq)) {
                    case "key" -> night = v.endsWith("_night");
                    case "feet" -> { String[] p = v.split(","); fx = Float.parseFloat(p[0]); fy = Float.parseFloat(p[1]); }
                    case "head" -> head = Float.parseFloat(v);
                    case "drift" -> drift = Drift.valueOf(v.toUpperCase(java.util.Locale.ROOT));
                    case "still" -> still = v.equals("1");
                    default -> { }
                }
            }
        } catch (RuntimeException e) { return null; }
        if (!(fx > 0 && fx < 1 && fy > 0 && fy < 1 && head >= 0 && head < fy)) return null;
        return new Look(fx, fy, head, drift, night, still);
    }

    interface Pixels { int at(int x, int y); }

    /** A smaller copy; every pixel is the middle of the ones it stands for. */
    static int[] shrink(Pixels p, int w, int h, int tw, int th) {
        int[] out = new int[tw * th];
        for (int y = 0; y < th; y++) for (int x = 0; x < tw; x++) {
            int x0 = x * w / tw, x1 = Math.max(x0 + 1, (x + 1) * w / tw), y0 = y * h / th, y1 = Math.max(y0 + 1, (y + 1) * h / th);
            int r = 0, g = 0, b = 0, n = 0;
            for (int yy = y0; yy < y1; yy += 2) for (int xx = x0; xx < x1; xx += 2) {
                int c = p.at(xx, yy);
                r += c >> 16 & 255; g += c >> 8 & 255; b += c & 255; n++;
            }
            out[y * tw + x] = 0xFF000000 | r / n << 16 | g / n << 8 | b / n;
        }
        return out;
    }

    /** A soft copy: along the rows, then down the columns. The edges stay as bright as they were. */
    static int[] blur(int[] p, int w, int h, int radius) { return pass(pass(p, w, h, radius, true), w, h, radius, false); }

    private static int[] pass(int[] p, int w, int h, int radius, boolean across) {
        int[] out = new int[p.length];
        int len = across ? w : h, n = 2 * radius + 1;
        for (int line = 0; line < (across ? h : w); line++) for (int i = 0; i < len; i++) {
            int r = 0, g = 0, b = 0;
            for (int k = -radius; k <= radius; k++) {
                int j = Math.max(0, Math.min(len - 1, i + k)), c = across ? p[line * w + j] : p[j * w + line];
                r += c >> 16 & 255; g += c >> 8 & 255; b += c & 255;
            }
            out[across ? line * w + i : i * w + line] = 0xFF000000 | r / n << 16 | g / n << 8 | b / n;
        }
        return out;
    }

    /** How much larger the picture is drawn so it fills a screen of this size. */
    public static float cover(int screenW, int screenH) { return cover(screenW, screenH, width, height); }

    static float cover(int screenW, int screenH, int w, int h) { return Math.max(screenW / (float) w, screenH / (float) h); }

    /**
     * Bit {@code i} at {@code t} seconds: x and y in the picture (0..1), size in screen units, how it is turned
     * and how clear it is. Always the same for the same moment, so nothing has to be remembered.
     */
    public static void bit(Drift kind, int i, double t, float[] out) {
        double a = spread(i, 0.6180339887), b = spread(i, 0.7548776662), c = spread(i, 0.5698402910);
        double x, y, size, turn, clear;
        switch (kind) {
            case SNOW -> {
                y = wrap(a + t * (0.035 + 0.03 * b)); x = b + 0.012 * Math.sin(t * (0.5 + c) + i) - 0.03 * y;
                size = 1.0 + 1.1 * c; turn = 0; clear = 0.85;
            }
            case POLLEN -> {
                y = 1 - wrap(a + t * (0.008 + 0.012 * b)); x = b + 0.02 * Math.sin(t * (0.25 + 0.3 * c) + i);
                size = 0.9 + 0.8 * c; turn = 0; clear = 0.35 + 0.35 * Math.sin(t * (0.9 + c) + i * 2.3);
            }
            default -> { // petals and leaves fall in slow curves, turning as they go
                y = wrap(a + t * (0.022 + 0.022 * b)); x = b + 0.035 * Math.sin(t * (0.35 + 0.35 * c) + i) + 0.10 * y;
                size = (kind == Drift.LEAVES ? 2.2 : 1.7) + 1.3 * c; turn = t * (0.5 + c) * (i % 2 == 0 ? 1 : -1) + i; clear = 0.9;
            }
        }
        double edge = Math.min(1, Math.min(y, 1 - y) * 9);
        out[0] = (float) wrap(x); out[1] = (float) y; out[2] = (float) size; out[3] = (float) turn; out[4] = (float) Math.max(0, clear * edge);
    }

    /** The colour of bit {@code i}, without its clearness. */
    public static int colour(Drift kind, int i, boolean night) {
        int c = switch (kind) {
            case PETALS -> i % 3 == 0 ? 0xF9CFE0 : i % 3 == 1 ? 0xF3A9C6 : 0xE98BB2;
            case LEAVES -> i % 3 == 0 ? 0xC8452B : i % 3 == 1 ? 0xDC7A2C : 0xE3A83A;
            case SNOW -> 0xF4F8FF;
            case POLLEN -> night ? 0xCDF26B : 0xFFF0BE;
        };
        if (!night || kind == Drift.POLLEN) return c;
        return (c >> 16 & 255) * 5 / 9 << 16 | (c >> 8 & 255) * 5 / 9 << 8 | (c & 255) * 7 / 9; // moonlight
    }

    private static double spread(int i, double step) { return wrap(i * step + 0.13); }
    private static double wrap(double v) { return v - Math.floor(v); }

    /** Fast at first, then settling: 0 at 0, 1 from 1 on. */
    public static float settle(double k) {
        double c = 1 - Math.max(0, Math.min(1, k));
        return (float) (1 - c * c * c);
    }
}
