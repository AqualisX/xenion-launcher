package com.xenoorigin.xenion.client;

/**
 * Makes the skybox pictures in code (equirectangular, ARGB): top row = straight up, middle row =
 * the horizon. Plain Java so it can run off the render thread and in tests.
 */
public final class SkyArt {
    public static final int W = 1024, H = 512;
    public static final String[] STYLES = { "aurora", "nebula", "dusk" };

    private SkyArt() {}

    public static int[] make(String style) {
        int[] px = new int[W * H];
        int lowest = (int) (H * 0.56); // a little below the horizon is all the dome shows
        for (int y = 0; y < H; y++) {
            int yy = Math.min(y, lowest);
            double el = (0.5 - (yy + 0.5) / H) * Math.PI;   // elevation, radians
            double h = Math.max(0, Math.sin(el));            // 0 horizon .. 1 straight up
            double ce = Math.cos(el);
            for (int x = 0; x < W; x++) {
                double az = (x + 0.5) / W * Math.PI * 2;
                double dx = Math.cos(az) * ce, dy = Math.sin(el), dz = Math.sin(az) * ce;
                double[] c;
                switch (style) {
                    case "nebula": c = nebula(dx, dy, dz, h); break;
                    case "dusk": c = dusk(dx, dy, dz, h, az); break;
                    default: c = aurora(dx, dy, dz, h, az); break;
                }
                px[y * W + x] = argb(c);
            }
        }
        return px;
    }

    // ---- the three skies

    private static double[] aurora(double x, double y, double z, double h, double az) {
        double[] c = mix(rgb(0x0E2446), rgb(0x03060F), Math.pow(h, 0.55));
        stars(c, x, y, z, h, 0.9);
        // curtains of light: a wavy band low in the sky, with fine up-and-down streaks
        double centre = 0.22 + 0.10 * fbm(Math.cos(az) * 1.6, Math.sin(az) * 1.6, 3.1, 3);
        double band = Math.exp(-Math.pow((h - centre) / 0.11, 2));
        double streaks = 0.55 + 0.45 * noise(Math.cos(az) * 38, Math.sin(az) * 38, h * 2.0);
        double sway = 0.5 + 0.5 * fbm(x * 2.2 + 7, z * 2.2, y * 1.5, 3);
        double glow = band * streaks * Math.pow(sway, 1.6) * 1.25;
        double up = clamp((h - centre) / 0.25 + 0.5);
        double[] col = mix(rgb(0x39FFA6), rgb(0x8A6BFF), up * 0.8);
        add(c, col, glow);
        // a soft glow just above the horizon
        add(c, rgb(0x1E8C8C), 0.25 * Math.exp(-h * 9) * (0.6 + 0.4 * sway));
        return c;
    }

    private static double[] nebula(double x, double y, double z, double h) {
        double[] c = mix(rgb(0x0B0A26), rgb(0x04030D), Math.pow(h, 0.6));
        // a milky band across the sky on a tilted circle
        double tilt = Math.abs(x * 0.35 + y * 0.80 - z * 0.48);
        double milky = Math.exp(-tilt * tilt * 18);
        double cloud = fbm(x * 2.4, y * 2.4, z * 2.4, 5);
        double cloud2 = fbm(x * 4.5 + 11, y * 4.5, z * 4.5 - 3, 4);
        add(c, rgb(0x7B3FE4), clamp((cloud - 0.42) * 2.2) * (0.35 + 0.65 * milky) * 0.9);
        add(c, rgb(0x2A6DF4), clamp((cloud2 - 0.48) * 2.4) * (0.3 + 0.7 * milky) * 0.8);
        add(c, rgb(0xFF5FA8), clamp((cloud * cloud2 - 0.30) * 3.0) * milky * 0.6);
        add(c, rgb(0xCFD8FF), milky * 0.10 * (0.5 + cloud2));
        stars(c, x, y, z, h, 1.0 + milky * 1.5);
        return c;
    }

    private static double[] dusk(double x, double y, double z, double h, double az) {
        // where the sun went down is warmer (west, along -x)
        double west = 0.5 + 0.5 * (-x / Math.max(1e-6, Math.sqrt(x * x + z * z)));
        double[] c;
        if (h < 0.12) c = mix(rgb(0xFF9A52), rgb(0xF0607A), h / 0.12);
        else if (h < 0.35) c = mix(rgb(0xF0607A), rgb(0x5B3C8F), (h - 0.12) / 0.23);
        else c = mix(rgb(0x5B3C8F), rgb(0x14163A), Math.pow((h - 0.35) / 0.65, 0.7));
        double[] cool = mix(rgb(0x5A6FB0), rgb(0x14163A), Math.pow(h, 0.6));
        c = mix(cool, c, 0.35 + 0.65 * west);
        // soft clouds low in the sky, lit pink from below
        double cl = fbm(x * 3.0, y * 9.0, z * 3.0, 5);
        double clouds = clamp((cl - 0.5) * 3.2) * Math.exp(-Math.pow((h - 0.16) / 0.13, 2));
        double[] lit = mix(rgb(0xFFC2A0), rgb(0x8E5C9E), clamp(h * 3));
        c = mix(c, lit, clouds * (0.45 + 0.4 * west));
        stars(c, x, y, z, h, clamp((h - 0.45) * 2) * 0.7);
        return c;
    }

    // ---- stars: a fixed random pattern on the direction, so they don't stretch near the top

    private static void stars(double[] c, double x, double y, double z, double h, double amount) {
        if (amount <= 0) return;
        double s = 180;
        long ix = (long) Math.floor(x * s), iy = (long) Math.floor(y * s), iz = (long) Math.floor(z * s);
        long k = hash(ix, iy, iz);
        double r = (k & 0xFFFF) / 65535.0;
        if (r > 0.991) {
            double b = ((k >>> 16) & 0xFF) / 255.0;
            double tint = ((k >>> 24) & 0xFF) / 255.0;
            double[] col = mix(rgb(0xBFD4FF), rgb(0xFFF1D6), tint);
            add(c, col, (0.35 + 0.65 * b * b) * amount * clamp(h * 6 + 0.2));
        }
    }

    // ---- noise (value noise on 3D directions: no seam where the picture wraps round)

    static double fbm(double x, double y, double z, int octaves) {
        double sum = 0, amp = 0.5, norm = 0;
        for (int i = 0; i < octaves; i++) {
            sum += noise(x, y, z) * amp;
            norm += amp;
            x *= 2.03; y *= 2.03; z *= 2.03;
            amp *= 0.5;
        }
        return sum / norm;
    }

    static double noise(double x, double y, double z) {
        long ix = (long) Math.floor(x), iy = (long) Math.floor(y), iz = (long) Math.floor(z);
        double fx = x - ix, fy = y - iy, fz = z - iz;
        double ux = fx * fx * (3 - 2 * fx), uy = fy * fy * (3 - 2 * fy), uz = fz * fz * (3 - 2 * fz);
        double a = lerp(lerp(v(ix, iy, iz), v(ix + 1, iy, iz), ux), lerp(v(ix, iy + 1, iz), v(ix + 1, iy + 1, iz), ux), uy);
        double b = lerp(lerp(v(ix, iy, iz + 1), v(ix + 1, iy, iz + 1), ux), lerp(v(ix, iy + 1, iz + 1), v(ix + 1, iy + 1, iz + 1), ux), uy);
        return lerp(a, b, uz);
    }

    private static double v(long x, long y, long z) { return (hash(x, y, z) & 0xFFFFFF) / (double) 0xFFFFFF; }

    static long hash(long x, long y, long z) {
        long h = x * 0x9E3779B97F4A7C15L ^ y * 0xC2B2AE3D27D4EB4FL ^ z * 0x165667B19E3779F9L;
        h ^= h >>> 31; h *= 0xBF58476D1CE4E5B9L; h ^= h >>> 29; h *= 0x94D049BB133111EBL; h ^= h >>> 32;
        return h;
    }

    // ---- small colour helpers (0..1 floats)

    private static double lerp(double a, double b, double t) { return a + (b - a) * t; }
    private static double clamp(double v) { return v < 0 ? 0 : v > 1 ? 1 : v; }

    private static double[] rgb(int c) { return new double[] { (c >> 16 & 255) / 255.0, (c >> 8 & 255) / 255.0, (c & 255) / 255.0 }; }

    private static double[] mix(double[] a, double[] b, double t) {
        t = clamp(t);
        return new double[] { lerp(a[0], b[0], t), lerp(a[1], b[1], t), lerp(a[2], b[2], t) };
    }

    private static void add(double[] c, double[] col, double amount) {
        for (int i = 0; i < 3; i++) c[i] += col[i] * amount;
    }

    private static int argb(double[] c) {
        // soft roll-off instead of a hard clip where bright light piles up
        int r = (int) Math.round(255 * (1 - Math.exp(-c[0] * 1.6)) / (1 - Math.exp(-1.6)));
        int g = (int) Math.round(255 * (1 - Math.exp(-c[1] * 1.6)) / (1 - Math.exp(-1.6)));
        int b = (int) Math.round(255 * (1 - Math.exp(-c[2] * 1.6)) / (1 - Math.exp(-1.6)));
        return 0xFF000000 | Math.min(255, r) << 16 | Math.min(255, g) << 8 | Math.min(255, b);
    }
}
