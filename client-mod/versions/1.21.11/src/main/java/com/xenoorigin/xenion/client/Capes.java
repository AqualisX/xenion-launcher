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
 * Fenix capes: the player's pick (the Fenix cape or their own picture) and a cloth simulation
 * per player. Your own picture never leaves the phone.
 *
 * The cape is a chain of {@link #SEGMENTS} pieces hanging from the top of your back, simulated
 * with real forces in your body's frame: gravity, air drag from how you actually move (so it
 * trails when you run and lifts when you fall), smoothed so it moves calmly, and a light flutter
 * only at high speed. It can't pass through your back and resists folding sharply, like fabric.
 */
public final class Capes {
    public static final int SEGMENTS = 8;
    public static final Set<String> PRESETS = Set.of("mark");
    /** Older picks from before there was one Fenix cape: shown as the Fenix cape. */
    private static final Set<String> OLD = Set.of("tide", "aurora", "frost", "abyss", "coral");
    private static final Identifier CUSTOM = Identifier.fromNamespaceAndPath("xenion-client", "cape/custom");
    /** Your picture, drawn smoothly (not in blocky pixels) since it's bigger than a normal cape. */
    private static final class Smooth extends DynamicTexture {
        Smooth(NativeImage img) {
            super(() -> "aqualis cape", img);
            this.sampler = com.mojang.blaze3d.systems.RenderSystem.getSamplerCache().getRepeat(com.mojang.blaze3d.textures.FilterMode.LINEAR);
        }
    }

    private static final Identifier MARK = Identifier.fromNamespaceAndPath("xenion-client", "textures/cape/mark.png");
    private static final Map<Integer, Sim> sims = new HashMap<>();
    private static long customStamp = -1, lastCheck;
    private static boolean customReady;
    private static long lastSweep;

    private Capes() {}

    /** One cape's state: the chain's points in model pixels (y down, z out behind you), and the body's motion. */
    public static final class Sim {
        public final float[] angle = new float[SEGMENTS];
        final float[] py = new float[SEGMENTS + 1], pz = new float[SEGMENTS + 1];
        final float[] oy = new float[SEGMENTS + 1], oz = new float[SEGMENTS + 1];
        double lx, ly, lz;
        float vf, vu;          // body speed forward / up (px/s), smoothed
        float time;
        long last;
        boolean started;
    }

    public static boolean on() { return AqualisConfig.on("cape"); }

    /** Entity id of another Fenix player to their preset cape (filled while their render state is built). */
    private static final Map<Integer, String> peerCapes = new java.util.concurrent.ConcurrentHashMap<>();

    public static void setPeerCape(int entityId, String preset) {
        if (preset == null) peerCapes.remove(entityId); else peerCapes.put(entityId, preset);
    }

    /** Another Fenix player's preset cape texture, or null. Pictures people upload are never shared. */
    public static Identifier peerTexture(int entityId) {
        String c = peerCapes.get(entityId);
        if (c != null && ShopWear.CAPES.contains(c)) return shop(c);
        if (c == null || !(PRESETS.contains(c) || OLD.contains(c))) return null;
        return MARK;
    }

    private static Identifier shop(String c) { return Identifier.fromNamespaceAndPath("xenion-client", "textures/cape/" + c + ".png"); }

    public static boolean physics() { return !"off".equals(AqualisConfig.str("cape_physics", "on")); }

    /** The texture to draw, or null for none (unknown pick, or the own picture isn't there). */
    public static Identifier texture() {
        String bought = ShopWear.cape();
        if (bought != null) return shop(bought);
        String style = AqualisConfig.str("cape_style", "mark");
        if (style.equals("custom")) return custom() ? CUSTOM : null;
        if (!PRESETS.contains(style) && !OLD.contains(style)) return null;
        return MARK;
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
            if (Files.size(f) > 6_000_000) { customReady = false; return false; }
            NativeImage img;
            try (InputStream in = Files.newInputStream(f)) { img = NativeImage.read(in); }
            int w = img.getWidth(), h = img.getHeight();
            // the launcher saves it as 64×32 or a 2:1 multiple of it
            if (w != h * 2 || w < 64 || w > 2048 || (w & (w - 1)) != 0) { img.close(); customReady = false; return false; }
            Minecraft.getInstance().getTextureManager().register(CUSTOM, new Smooth(img));
            customReady = true;
        } catch (Exception e) {
            customReady = false;
        }
        return customReady;
    }

    static final float LEN = 16f / SEGMENTS;
    static final float GRAVITY = 160f;   // px/s², about 10 m/s²
    static final float DRAG = 6f;        // per second: how hard moving air pulls the cloth along (high = calm)
    static final float BACK = 2.05f;     // the back of the body (z), where the cape hangs from
    static final float BEND = (float) Math.toRadians(22);  // most one piece bends from the one above
    static final float MIN = (float) Math.toRadians(4);    // hangs just off the back and legs
    static final float MAX = (float) Math.toRadians(110);  // at most a little past level behind

    /**
     * Steps one player's cape. x/y/z are where the player is drawn this frame (blocks), bodyRot the
     * way their body faces (degrees). lean/flap are the game's own cape values, used when physics is off.
     */
    public static Sim step(int id, double x, double y, double z, float bodyRot, float lean, float flap) {
        long now = System.nanoTime();
        Sim s = sims.computeIfAbsent(id, k -> new Sim());
        if (!s.started || !physics()) {
            reset(s, x, y, z, now);
            if (!physics()) { float base = 6f + lean / 2f + flap; java.util.Arrays.fill(s.angle, base); return s; }
        }
        float dt = Math.min(0.05f, (now - s.last) / 1e9f);
        if (dt < 0.001f) return s; // drawn twice in one frame (e.g. the inventory): already stepped
        s.last = now;

        // the body's motion in its own frame: forward and up, in px/s
        double dx = x - s.lx, dy = y - s.ly, dz = z - s.lz;
        s.lx = x; s.ly = y; s.lz = z;
        if (dx * dx + dy * dy + dz * dz > 9.0) { reset(s, x, y, z, now); return s; } // teleported
        double yaw = Math.toRadians(bodyRot);
        float fwd = (float) ((-Math.sin(yaw) * dx + Math.cos(yaw) * dz) * 16.0 / dt);
        float up = (float) (dy * 16.0 / dt);
        // smooth over ~0.15 s: drawn positions jitter frame to frame, and the cloth shouldn't
        float k = Math.min(1f, dt / 0.15f);
        s.vf += (clamp(fwd, 600f) - s.vf) * k;
        s.vu += (clamp(up, 600f) - s.vu) * k;
        s.time += dt;

        int steps = Math.max(1, (int) Math.ceil(dt / (1f / 60f)));
        float h = dt / steps;
        for (int n = 0; n < steps; n++) integrate(s, h);
        for (int i = 0; i < SEGMENTS; i++) {
            s.angle[i] = (float) Math.toDegrees(Math.atan2(s.pz[i + 1] - s.pz[i], s.py[i + 1] - s.py[i]));
        }
        sweep(now);
        return s;
    }

    /** One small step: forces on each point, then the cloth's length, stiffness and the back. */
    static void integrate(Sim s, float h) {
        // in the body's frame "behind" is +z and "down" is +y; the air moves past at minus the body's speed
        float windZ = s.vf * 0.35f, windY = s.vu * 0.5f; // air speed relative to the body, along +z and +y
        // flutter only when really fast (sprint-jumping, elytra), and only a little
        float strong = clamp(((float) Math.sqrt(windZ * windZ + windY * windY) - 40f) / 80f, 1f);
        if (strong < 0f) strong = 0f;
        for (int i = 1; i <= SEGMENTS; i++) {
            float vy = (s.py[i] - s.oy[i]) / h, vz = (s.pz[i] - s.oz[i]) / h;
            float ay = GRAVITY + DRAG * (windY - vy);
            float az = DRAG * (windZ - vz);
            // flutter: the free end shivers in strong wind
            float t = i / (float) SEGMENTS;
            az += (float) Math.sin(s.time * 9f + i * 1.1f) * 35f * strong * t * t;
            float ny = s.py[i] + (s.py[i] - s.oy[i]) * 0.95f + ay * h * h;
            float nz = s.pz[i] + (s.pz[i] - s.oz[i]) * 0.95f + az * h * h;
            s.oy[i] = s.py[i]; s.oz[i] = s.pz[i];
            s.py[i] = ny; s.pz[i] = nz;
        }
        // then the cloth itself, from the shoulders down: each piece keeps its length, bends at most
        // BEND from the one above (fabric doesn't fold flat) and stays behind the back (angle ≥ MIN)
        s.py[0] = 0f; s.pz[0] = BACK;
        float prev = Float.NaN;
        for (int i = 1; i <= SEGMENTS; i++) {
            float a = (float) Math.atan2(s.pz[i] - s.pz[i - 1], s.py[i] - s.py[i - 1]);
            if (!Float.isNaN(prev)) a = Math.max(prev - BEND, Math.min(prev + BEND, a));
            a = Math.max(MIN, Math.min(MAX, a));
            s.py[i] = s.py[i - 1] + LEN * (float) Math.cos(a);
            s.pz[i] = s.pz[i - 1] + LEN * (float) Math.sin(a);
            prev = a;
        }
    }

    private static void reset(Sim s, double x, double y, double z, long now) {
        for (int i = 0; i <= SEGMENTS; i++) {
            s.py[i] = s.oy[i] = i * LEN * (float) Math.cos(MIN);
            s.pz[i] = s.oz[i] = BACK + i * LEN * (float) Math.sin(MIN);
        }
        java.util.Arrays.fill(s.angle, (float) Math.toDegrees(MIN));
        s.lx = x; s.ly = y; s.lz = z;
        s.vf = s.vu = 0f;
        s.last = now; s.started = true;
    }

    private static float clamp(float v, float m) { return Math.max(-m, Math.min(m, v)); }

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
