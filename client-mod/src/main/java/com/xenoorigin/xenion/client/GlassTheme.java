package com.xenoorigin.xenion.client;

/**
 * The look of every Fenix screen in the game: light or dark, one of three styles, and an accent
 * colour. Only colours and sizes live here (no drawing), so both game versions share it.
 *
 * Styles: FROST is frosted glass (a blurred, tinted panel); CLEAR is see-through glass that lets
 * the game show; BLOCK is square and solid, close to the game's own menus.
 */
public final class GlassTheme {
    public enum Style { FROST, CLEAR, BLOCK }

    /** Accent colours the player can pick from; the first is the Fenix default. */
    public static final int[] ACCENTS = { 0xFF1D5FE6, 0xFF4C6FFF, 0xFF8B5CF6, 0xFF36C6FF, 0xFF30A46C, 0xFFF5A524, 0xFFF2F3F5 };

    private GlassTheme() {}

    public static boolean light() { return "light".equals(AqualisConfig.str("ui_mode", "dark")); }

    public static Style style() {
        return switch (AqualisConfig.str("ui_style", "frost")) {
            case "clear" -> Style.CLEAR;
            case "block" -> Style.BLOCK;
            default -> Style.FROST;
        };
    }

    /** The accent as 0xAARRGGBB; a bad or missing value gives the Fenix blue. */
    public static int accent() { return parseColor(AqualisConfig.str("ui_accent", ""), ACCENTS[0]); }

    /** "#RRGGBB" or "RRGGBB" to an opaque colour, or {@code fallback}. */
    public static int parseColor(String s, int fallback) {
        if (s == null) return fallback;
        String t = s.startsWith("#") ? s.substring(1) : s;
        if (t.length() != 6) return fallback;
        try { return 0xFF000000 | Integer.parseInt(t, 16); } catch (NumberFormatException e) { return fallback; }
    }

    /** Corner radius in GUI pixels for a size class: 0 small (chips), 1 normal (buttons), 2 large (panels). */
    public static int radius(int size) {
        if (style() == Style.BLOCK) return 0;
        return size <= 0 ? 4 : size == 1 ? 6 : 10;
    }

    /** The panel's own fill, drawn over the blurred game. */
    public static int panel() {
        boolean l = light();
        return switch (style()) {
            case CLEAR -> l ? 0x73F4F6FA : 0x59060B12;
            case BLOCK -> l ? 0xF0E9EBEF : 0xF00A0F16;
            default -> l ? 0xC7F4F6FA : 0xB3060B12;
        };
    }

    /** Fill of a card or row inside a panel. */
    public static int card(boolean hot) {
        boolean l = light();
        if (style() == Style.BLOCK) return l ? (hot ? 0xFFD9DCE2 : 0xFFE1E4E9) : (hot ? 0xFF1C242C : 0xFF121820);
        return l ? (hot ? 0x26000000 : 0x14000000) : (hot ? 0x26FFFFFF : 0x12FFFFFF);
    }

    /** The light edge around glass. */
    public static int rim(boolean hot) {
        if (style() == Style.BLOCK) return light() ? 0x33000000 : (hot ? 0x59FFFFFF : 0x26FFFFFF);
        return light() ? (hot ? 0xB3FFFFFF : 0x99FFFFFF) : (hot ? 0x66FFFFFF : 0x33FFFFFF);
    }

    /** The highlight across the top of a panel; none on BLOCK. */
    public static int sheen() {
        if (style() == Style.BLOCK) return 0;
        return light() ? 0x40FFFFFF : 0x14FFFFFF;
    }

    public static int shadow() { return style() == Style.CLEAR ? 0x40000000 : 0x73000000; }

    public static int text() { return light() ? 0xFF14161B : 0xFFEEF1F4; }

    public static int textDim() { return light() ? 0xFF5B606B : 0xFFA3AAB6; }

    public static int textFaint() { return light() ? 0xFF8A8F99 : 0xFF70767E; }

    public static int line() { return light() ? 0x1F000000 : 0x1AFFFFFF; }

    public static int danger() { return 0xFFE5484D; }

    public static int ok() { return 0xFF30A46C; }

    /** Text on top of the accent: dark on light accents, white on dark ones. */
    public static int onAccent() { return luminance(accent()) > 0.6 ? 0xFF0B0B0D : 0xFFFFFFFF; }

    /** The accent at a given alpha (0..255). */
    public static int accentText() { return light() ? accent() : mix(accent(), 0xFFFFFFFF, 0.45f); }

    /** The accent colour, see-through. */
    public static int accentAlpha(int alpha) { return (accent() & 0x00FFFFFF) | (Math.max(0, Math.min(255, alpha)) << 24); }

    /** Mixes two colours, t = 0 gives a, 1 gives b. */
    public static int mix(int a, int b, float t) {
        t = Math.max(0f, Math.min(1f, t));
        int r = 0;
        for (int shift = 0; shift <= 24; shift += 8) {
            int ca = (a >>> shift) & 0xFF, cb = (b >>> shift) & 0xFF;
            r |= Math.round(ca + (cb - ca) * t) << shift;
        }
        return r;
    }

    static double luminance(int c) {
        return (0.2126 * ((c >> 16) & 0xFF) + 0.7152 * ((c >> 8) & 0xFF) + 0.0722 * (c & 0xFF)) / 255.0;
    }
}
