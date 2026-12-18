package com.xenoorigin.xenion.client;

import net.minecraft.client.Minecraft;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Player;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The vampire wings from the Shop: the same shape as the launcher (vampire_wings.txt, made by
 * tools/make-vampire-wings.py) on the same 1024x512 picture. You wear them when the launcher says you own them
 * ("wings" = 1); other Aqualis players show theirs when the player list says they own them.
 * They move with the player (WingMotion): beating, flying, gliding, walking, sprinting, sneaking,
 * swimming, jumping, landing, turning and getting hit.
 * Their aura ("wings_mist"): our own red mist dripping off the skin's edges and two bats circling
 * them (see WingAura), never the game's own particles.
 */
public final class Wings {
    private Wings() {}

    public static final String ITEM = "vampire_wings";
    public static final Identifier TEXTURE = Identifier.fromNamespaceAndPath("xenion-client", "textures/cosmetic/wings_vampire.png");
    private static final String MODEL = "/assets/xenion-client/cosmetic/vampire_wings.txt";
    static final long START = System.nanoTime();
    /** One beat: 2.2 radians a second, about 2.9 seconds. */
    static final float BEAT = 2.2f;

    public static final float TEX_W = 1024f, TEX_H = 512f;

    /**
     * One wing, in the body's own game space; [px,py,pz] (blocks) is the point it swings round.
     * quads: STRIDE floats a quad (see quad()); glow the same for the
     * glowing rim; edge: points (blocks) the mist drips from.
     */
    public record Piece(boolean right, float px, float py, float pz, float[] quads, float[] glow, float[] edge) {}

    private static List<Piece> pieces;

    public static boolean mine() { return AqualisConfig.on("wings"); }
    public static boolean mist() { return !"off".equals(AqualisConfig.str("wings_mist", "on")); }

    /** Whether this "wear" value from the player list has the wings. */
    public static boolean in(String wear) {
        if (wear == null) return false;
        for (String s : wear.split(",")) if (ITEM.equals(s.trim())) return true;
        return false;
    }

    /** Whether this player shows wings: you by your setting, others by the player list. */
    public static boolean wears(Player p) {
        Minecraft mc = Minecraft.getInstance();
        if (p == mc.player) return mine();
        return in(Badges.wearOf(p.getGameProfile().name()));
    }

    // ---- how the wings move, per player (entity id): see WingMotion ----

    private static final class Track {
        final WingMotion.State motion = new WingMotion.State();
        long at = System.nanoTime();
        boolean flying, gliding, onGround = true, sprinting, sneaking, swimming, hurt;
        float dy, speed, walkPos, walkAmount, yaw;
        int lastHurt;
    }
    private static final Map<Integer, Track> tracks = new ConcurrentHashMap<>();

    /** Called while the player's render state is built (see AvatarRendererMixin): what they're doing now. */
    public static void update(Player p, int id, float walkPos, float walkAmount, float bodyYaw) {
        boolean on = wears(p) && !p.isInvisible() && !p.isSpectator();
        if (!on) { tracks.remove(id); return; }
        Track s = tracks.computeIfAbsent(id, k -> new Track());
        var v = p.getDeltaMovement();
        s.flying = p.getAbilities().flying;
        s.gliding = p.isFallFlying();
        s.onGround = p.onGround();
        s.dy = (float) v.y;
        s.speed = (float) Math.sqrt(v.x * v.x + v.z * v.z);
        s.sprinting = p.isSprinting();
        s.sneaking = p.isCrouching();
        s.swimming = p.isSwimming() || (p.isInWater() && !p.onGround());
        s.walkPos = walkPos; s.walkAmount = walkAmount; s.yaw = bodyYaw;
        // a new hit: hurtTime jumps back up
        if (p.hurtTime > s.lastHurt) s.hurt = true;
        s.lastHurt = p.hurtTime;
        if (tracks.size() > 256) tracks.keySet().removeIf(k -> k != id);
    }

    public static boolean on(int id) { return tracks.containsKey(id); }

    /** Moves this player's wings on to now; null when they have none. */
    public static WingMotion.State motion(int id) {
        Track s = tracks.get(id);
        if (s == null) return null;
        long now = System.nanoTime();
        float dt = (now - s.at) / 1e9f;
        s.at = now;
        WingMotion.step(s.motion, s.flying, s.gliding, s.onGround, s.dy, s.speed, s.sprinting, s.sneaking, s.swimming,
            s.walkPos, s.walkAmount, s.yaw, s.hurt, dt);
        s.hurt = false;
        return s.motion;
    }

    public static List<Piece> pieces() {
        if (pieces == null) pieces = load();
        return pieces;
    }

    // ---- the model: launcher model px (y up from the feet, front +z, player's right = -x) to the body's
    //      game space (pivot at the neck, 24 px up, y down, front -z): y' = 24 - y, z' = -z

    private static List<Piece> load() {
        List<Piece> out = new ArrayList<>();
        try (InputStream in = Wings.class.getResourceAsStream(MODEL)) {
            if (in == null) return out;
            BufferedReader r = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8));
            List<String[]> lines = new ArrayList<>();
            for (String l; (l = r.readLine()) != null; ) lines.add(l.trim().split("\\s+"));
            return build(lines);
        } catch (Exception e) {
            return out;
        }
    }

    static List<Piece> build(List<String[]> lines) {
        List<Piece> out = new ArrayList<>();
        boolean open = false, right = false;
        float px = 0, py = 0, pz = 0;
        Floats quads = new Floats(), glow = new Floats(), edge = new Floats();
        for (String[] p : lines) {
            try {
                switch (p[0]) {
                    case "piece" -> {
                        if (open) out.add(new Piece(right, px, py, pz, quads.get(), glow.get(), edge.get()));
                        open = p.length >= 9 && ITEM.equals(p[1]);
                        quads = new Floats(); glow = new Floats(); edge = new Floats();
                        if (!open) continue;
                        right = "FLAP_RIGHT".equals(p[3]);
                        px = f(p[6]) / 16f; py = (24f - f(p[7])) / 16f; pz = -f(p[8]) / 16f;
                    }
                    case "quad", "glow" -> {
                        if (!open || p.length < 21) continue;
                        (("quad".equals(p[0])) ? quads : glow).add(quad(p));
                    }
                    case "edge" -> {
                        if (!open || p.length < 4) continue;
                        edge.add(new float[]{f(p[1]) / 16f, (24f - f(p[2])) / 16f, -f(p[3]) / 16f});
                    }
                    default -> { }
                }
            } catch (NumberFormatException ignored) { }
        }
        if (open) out.add(new Piece(right, px, py, pz, quads.get(), glow.get(), edge.get()));
        return out;
    }

    private static float f(String s) { return Float.parseFloat(s); }

    /** Per corner: x y z (blocks, game space) u v (0..1) nx ny nz; 32 floats a quad. */
    static final int STRIDE = 32;

    /** One quad line: launcher model px to the body's game space (x, 24 - y, -z) / 16; normals (x, -y, -z). */
    static float[] quad(String[] p) {
        float[] q = new float[STRIDE];
        for (int k = 0; k < 4; k++) {
            q[k * 8] = f(p[1 + k * 3]) / 16f;
            q[k * 8 + 1] = (24f - f(p[2 + k * 3])) / 16f;
            q[k * 8 + 2] = -f(p[3 + k * 3]) / 16f;
            q[k * 8 + 3] = f(p[13 + k * 2]) / TEX_W;
            q[k * 8 + 4] = f(p[14 + k * 2]) / TEX_H;
        }
        if (p.length >= 33) {
            for (int k = 0; k < 4; k++) {
                q[k * 8 + 5] = f(p[21 + k * 3]);
                q[k * 8 + 6] = -f(p[22 + k * 3]);
                q[k * 8 + 7] = -f(p[23 + k * 3]);
            }
        } else {
            // the face's own normal, from its corners
            float ax = q[16] - q[0], ay = q[17] - q[1], az = q[18] - q[2];
            float bx = q[24] - q[8], by = q[25] - q[9], bz = q[26] - q[10];
            float nx = ay * bz - az * by, ny = az * bx - ax * bz, nz = ax * by - ay * bx;
            float len = (float) Math.sqrt(nx * nx + ny * ny + nz * nz);
            if (len < 1e-9f) { nx = 0; ny = 0; nz = 1; len = 1; }
            for (int k = 0; k < 4; k++) { q[k * 8 + 5] = nx / len; q[k * 8 + 6] = ny / len; q[k * 8 + 7] = nz / len; }
        }
        return q;
    }

    private static final class Floats {
        private float[] a = new float[256];
        private int n;
        void add(float[] v) {
            if (n + v.length > a.length) a = java.util.Arrays.copyOf(a, Math.max(a.length * 2, n + v.length));
            System.arraycopy(v, 0, a, n, v.length);
            n += v.length;
        }
        float[] get() { return java.util.Arrays.copyOf(a, n); }
    }

    /** The wing's skin, bones and claws, lit by the world like the player. */
    static void drawQuads(PoseStack.Pose p, VertexConsumer v, float[] q, int light) {
        for (int o = 0; o + 8 <= q.length; o += 8) {
            v.addVertex(p, q[o], q[o + 1], q[o + 2]).setColor(0xFFFFFFFF).setUv(q[o + 3], q[o + 4])
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(p, q[o + 5], q[o + 6], q[o + 7]);
        }
    }

    /** The glowing rim: full bright, pulsing a little with the beat. */
    static void drawGlow(PoseStack.Pose p, VertexConsumer v, float[] q, float strength) {
        int a = Math.max(0, Math.min(255, (int) (255 * strength)));
        int col = (a << 24) | 0xFFFFFF;
        for (int o = 0; o + 8 <= q.length; o += 8) {
            v.addVertex(p, q[o], q[o + 1], q[o + 2]).setColor(col).setUv(q[o + 3], q[o + 4])
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(0xF000F0).setNormal(p, 0f, 0f, 1f);
        }
    }
}
