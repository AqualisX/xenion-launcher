package com.xenoorigin.xenion.client;

import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;

import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.Set;

/**
 * Aqualis capes: the player's pick (an Aqualis design or their own picture) and a small cloth
 * simulation per player. Only your own cape is drawn; your own picture never leaves the phone.
 * The cape is a strip of {@link #SEGMENTS} pieces; each piece swings toward where the wind of your
 * movement pushes it, pulled along by the piece above it, so it ripples, trails and settles.
 */
public final class Capes {
    public static final int SEGMENTS = 8;
    public static final Set<String> PRESETS = Set.of("tide", "aurora", "mark", "frost", "abyss", "coral");
    private static final Identifier CUSTOM = Identifier.fromNamespaceAndPath("xenion-client", "cape/custom");
    private static final Map<Integer, Sim> sims = new HashMap<>();
    private static long customStamp = -1, lastCheck;
    private static boolean customReady;
    private static long lastSweep;

    private Capes() {}

    /** One cape's state: angle of each piece from hanging straight down (degrees, + = out behind you). */
    public static final class Sim {
        public final float[] angle = new float[SEGMENTS];
        public final float[] speed = new float[SEGMENTS];
        public float time;
        long last;
        boolean started;
    }

    public static boolean on() { return AqualisConfig.on("cape"); }

    /** Entity id of another Aqualis player to their preset cape (filled while their render state is built). */
    private static final Map<Integer, String> peerCapes = new java.util.concurrent.ConcurrentHashMap<>();

    public static void setPeerCape(int entityId, String preset) {
        if (preset == null) peerCapes.remove(entityId); else peerCapes.put(entityId, preset);
    }

    /** Another Aqualis player's preset cape texture, or null. Pictures people upload are never shared. */
    public static Identifier peerTexture(int entityId) {
        String c = peerCapes.get(entityId);
        if (c == null || !PRESETS.contains(c)) return null;
        return Identifier.fromNamespaceAndPath("xenion-client", "textures/cape/" + c + ".png");
    }

    public static boolean physics() { return !"off".equals(AqualisConfig.str("cape_physics", "on")); }

    /** The texture to draw, or null for none (unknown pick, or the own picture isn't there). */
    public static Identifier texture() {
        String style = AqualisConfig.str("cape_style", "tide");
        if (style.equals("custom")) return custom() ? CUSTOM : null;
        if (!PRESETS.contains(style)) return null;
        return Identifier.fromNamespaceAndPath("xenion-client", "textures/cape/" + style + ".png");
    }

    /** Loads config/aqualis-cape.png (checked every 2 seconds for changes). Render thread. */
    private static boolean custom() {
        long now = System.currentTimeMillis();
        if (now - lastCheck < 2000) return customReady;
        lastCheck = now;
        Path f = AqualisConfig.dir().resolve("aqualis-cape.png");
        try {
            if (!Files.isRegularFile(f)) { customReady = false; return false; }
            long stamp = Files.getLastModifiedTime(f).toMillis() ^ Files.size(f);
            if (stamp == customStamp) return customReady;
            customStamp = stamp;
            if (Files.size(f) > 2_000_000) { customReady = false; return false; }
            NativeImage img;
            try (InputStream in = Files.newInputStream(f)) { img = NativeImage.read(in); }
            int w = img.getWidth(), h = img.getHeight();
            // the launcher saves it as 64×32 or a 2:1 multiple of it
            if (w != h * 2 || w < 64 || w > 1024 || (w & (w - 1)) != 0) { img.close(); customReady = false; return false; }
            Minecraft.getInstance().getTextureManager().register(CUSTOM, new DynamicTexture(() -> "aqualis cape", img));
            customReady = true;
        } catch (Exception e) {
            customReady = false;
        }
        return customReady;
    }

    /** Steps one player's cape and returns it. lean/lean2/flap are the game's own cape values for this frame. */
    public static Sim step(int id, float lean, float lean2, float flap) {
        long now = System.nanoTime();
        Sim s = sims.computeIfAbsent(id, k -> new Sim());
        float base = 6f + lean / 2f + flap;
        if (!s.started) {
            for (int i = 0; i < SEGMENTS; i++) s.angle[i] = base;
            s.started = true; s.last = now;
        }
        float dt = Math.min(0.05f, (now - s.last) / 1e9f);
        s.last = now;
        if (!physics()) {
            for (int i = 0; i < SEGMENTS; i++) { s.angle[i] = base; s.speed[i] = 0; }
            return s;
        }
        if (dt <= 0f) return s;
        s.time += dt;
        float wind = Math.max(0f, Math.min(1f, lean / 40f));
        // a few small steps keep the springs steady at any frame rate
        int steps = Math.max(1, (int) Math.ceil(dt / 0.008f));
        float h = dt / steps;
        for (int n = 0; n < steps; n++) {
            for (int i = 0; i < SEGMENTS; i++) {
                float k = i / (float) (SEGMENTS - 1);
                float gust = (float) Math.sin(s.time * (2.2f + wind * 5f) + i * 0.9f) * (1.5f + wind * 9f) * k;
                float target = base * (1f + 0.45f * k) + gust;
                float above = i == 0 ? base : s.angle[i - 1];
                float acc = 55f * (target - s.angle[i]) + 70f * (above - s.angle[i]) - 11f * s.speed[i];
                s.speed[i] += acc * h;
                s.angle[i] += s.speed[i] * h;
            }
        }
        for (int i = 0; i < SEGMENTS; i++) {
            float min = i == 0 ? 0f : Math.max(0f, s.angle[i - 1] - 28f);
            float max = i == 0 ? 110f : Math.min(120f, s.angle[i - 1] + 28f);
            if (s.angle[i] < min) { s.angle[i] = min; s.speed[i] = Math.max(0f, s.speed[i]); }
            if (s.angle[i] > max) { s.angle[i] = max; s.speed[i] = Math.min(0f, s.speed[i]); }
        }
        sweep(now);
        return s;
    }

    /** Forget capes of players we haven't drawn for 10 seconds. */
    private static void sweep(long now) {
        if (now - lastSweep < 5_000_000_000L) return;
        lastSweep = now;
        for (Iterator<Sim> it = sims.values().iterator(); it.hasNext(); ) {
            if (now - it.next().last > 10_000_000_000L) it.remove();
        }
        if (peerCapes.size() > 64) peerCapes.clear(); // refilled on the next frame for players in view
    }
}
