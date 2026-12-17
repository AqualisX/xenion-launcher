package com.xenoorigin.xenion.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.world.entity.player.Player;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Idle stands: after standing still for a few seconds, you (seen from third person) and other
 * Aqualis players ease into one of the stands made in the pose editor, the same ones Home shows,
 * and switch between them at random every so often. Moving, sneaking, swinging or using an item
 * lets go at once. Only the drawing changes; nothing is sent anywhere. The pick comes from the
 * player's name and the clock, so every Aqualis player sees the same stand. Follows the Emotes toggle.
 */
public final class Stands {
    /** Seconds standing still before the stand starts, and how long easing in takes. */
    static final float IDLE_AFTER = 4f, EASE_IN = 0.8f, EASE_OUT = 0.2f;
    /** Each stand is held for one slot of this many seconds, with a short blend into the next. */
    static final long SLOT_MS = 15_000L;
    static final float SWITCH = 1.2f;

    /**
     * Stands in the pose editor's numbers (aqualis-pose.json): degrees per part, x/y/z, turned
     * z first, then x, then y, with y up and the front at +z. Order: head, body, rightArm,
     * leftArm, rightLeg, leftLeg; then breath, sway, headNod, headTurn.
     */
    static final float[][][] EDITOR = {
        { {0f, 0f, 0f}, {0f, 0f, 0f}, {-10f, -144f, 10f}, {-10f, 22f, 8f}, {-3f, -27f, -6f}, {0f, 17f, 1.5f}, {1f, 3f, 3f, 6f} },
        { {7.7f, 25.5f, 0f}, {0.1f, 0f, -1.2f}, {-10f, -144f, 10f}, {-117.8f, 22f, -63.2f}, {4.5f, -27f, -12.4f}, {0.8f, 17f, 6.2f}, {1f, 3f, 3f, 6f} },
    };
    /** The stands that passed the salute check (see {@link #saluteLike}). */
    static final List<float[][]> STANDS = new ArrayList<>();
    static {
        for (float[][] s : EDITOR) if (!saluteLike(s[2], s[3]) && !saluteLike(s[3], s[2])) STANDS.add(s);
    }

    private static final class Still { double x, y, z; long since, fadeStart; float weight, fadeFrom; }
    private static final Map<Integer, Still> still = new ConcurrentHashMap<>();
    /** Entity id → [stand weight 0..1, player name] for this frame. */
    private static final Map<Integer, Object[]> frame = new ConcurrentHashMap<>();

    private Stands() {}

    /** While the render state is built: how far into a stand this player is. */
    public static void bind(Player p, int entityId, boolean isMine, boolean emoting) {
        frame.remove(entityId);
        if (!Emotes.on() || STANDS.isEmpty()) { still.remove(entityId); return; }
        String name = p.getGameProfile().name();
        if (!isMine && !Badges.isPeer(name)) return;
        long now = System.nanoTime();
        Still s = still.computeIfAbsent(entityId, k -> { Still n = new Still(); n.x = p.getX(); n.y = p.getY(); n.z = p.getZ(); n.since = now; return n; });
        double dx = p.getX() - s.x, dy = p.getY() - s.y, dz = p.getZ() - s.z;
        boolean calm = dx * dx + dy * dy + dz * dz < 1e-4 && p.onGround() && !p.isShiftKeyDown() && !p.isPassenger()
            && !p.isSwimming() && !p.isFallFlying() && !p.isSleeping() && !p.isUsingItem() && p.swingTime == 0
            && p.hurtTime == 0 && !emoting && !(isMine && Minecraft.getInstance().options.getCameraType().isFirstPerson());
        s.x = p.getX(); s.y = p.getY(); s.z = p.getZ();
        float w;
        if (calm) {
            w = ease(((now - s.since) / 1e9f - IDLE_AFTER) / EASE_IN);
            s.weight = w; s.fadeStart = 0;
        } else {
            s.since = now;
            if (s.weight > 0f && s.fadeStart == 0) { s.fadeStart = now; s.fadeFrom = s.weight; }
            w = s.fadeStart == 0 ? 0f : s.fadeFrom * (1f - Math.min(1f, (now - s.fadeStart) / 1e9f / EASE_OUT));
            if (w <= 0f) { w = 0f; s.weight = 0f; s.fadeStart = 0; }
        }
        if (still.size() > 256) still.clear();
        if (w <= 0f) return;
        frame.put(entityId, new Object[] { w, name.toLowerCase(Locale.ROOT) });
        if (frame.size() > 256) frame.clear();
    }

    /** After the game posed the model: blend it toward the stand. */
    public static void pose(PlayerModel m, int entityId) {
        Object[] f = frame.get(entityId);
        if (f == null) return;
        float k = (Float) f[0];
        float[][] st = standNow((String) f[1], System.currentTimeMillis());
        float t = (System.nanoTime() % 1_000_000_000_000L) / 1e9f;
        float breath = st[6][0] * (float) Math.sin(t * 1.6), sway = st[6][1] * (float) Math.sin(t * 0.8);
        float nod = st[6][2] * (float) Math.sin(t * 0.7), turn = st[6][3] * (float) Math.sin(t * 0.4);
        float[] ra = {st[2][0] + sway, st[2][1], st[2][2] - breath};
        float[] la = {st[3][0] - sway, st[3][1], st[3][2] + breath};
        float[] hd = toGame(st[0][0] + nod, st[0][1] + turn, st[0][2]);
        // the head keeps looking where the player looks; the stand only adds its tilt
        m.head.xRot += hd[0] * k; m.head.yRot += hd[1] * k; m.head.zRot += hd[2] * k;
        set(m.body, toGame(st[1][0], st[1][1], st[1][2]), k);
        set(m.rightArm, toGame(ra[0], ra[1], ra[2]), k);
        set(m.leftArm, toGame(la[0], la[1], la[2]), k);
        set(m.rightLeg, toGame(st[4][0], st[4][1], st[4][2]), k);
        set(m.leftLeg, toGame(st[5][0], st[5][1], st[5][2]), k);
    }

    /** The stand for this player at this time, blending into the next slot's near its end. */
    static float[][] standNow(String name, long ms) {
        long slot = Math.floorDiv(ms, SLOT_MS);
        float into = (ms - slot * SLOT_MS) / 1000f, left = SLOT_MS / 1000f - into;
        float[][] a = STANDS.get(pick(name, slot));
        if (left >= SWITCH) return a;
        float[][] b = STANDS.get(pick(name, slot + 1));
        return a == b ? a : mix(a, b, ease(1f - left / SWITCH));
    }

    static int pick(String name, long slot) {
        long h = (name.hashCode() * 0x9E3779B97F4A7C15L) ^ (slot * 0xC2B2AE3D27D4EB4FL);
        h ^= h >>> 29; h *= 0xBF58476D1CE4E5B9L; h ^= h >>> 32;
        return (int) Math.floorMod(h, (long) STANDS.size());
    }

    static float[][] mix(float[][] a, float[][] b, float k) {
        float[][] r = new float[a.length][];
        for (int i = 0; i < a.length; i++) {
            r[i] = new float[a[i].length];
            for (int j = 0; j < a[i].length; j++) r[i][j] = a[i][j] + (b[i][j] - a[i][j]) * k;
        }
        return r;
    }

    /**
     * Editor angles (degrees; z, then x, then y; y up, front +z) → the game's model angles
     * (radians; x, then y, then z; y down, front -z). The two spaces differ by a half turn about x,
     * so build the editor's rotation, flip it, and read it back in the game's order.
     */
    static float[] toGame(float xDeg, float yDeg, float zDeg) {
        double[][] r = matrix(xDeg, yDeg, zDeg);
        // flip: C·R·C with C = diag(1,-1,-1)
        double[][] g = new double[3][3];
        double[] c = {1, -1, -1};
        for (int i = 0; i < 3; i++) for (int j = 0; j < 3; j++) g[i][j] = c[i] * r[i][j] * c[j];
        // g = Rz(c)·Ry(b)·Rx(a)
        double b = Math.asin(Math.max(-1, Math.min(1, -g[2][0])));
        double a = Math.atan2(g[2][1], g[2][2]);
        double cz = Math.atan2(g[1][0], g[0][0]);
        // the same turn can be written two ways; take the one nearer to standing straight,
        // so easing in from the game's own pose doesn't swing the limb round the long way
        double a2 = wrap(a + Math.PI), b2 = wrap(Math.PI - b), c2 = wrap(cz + Math.PI);
        if (Math.abs(a2) + Math.abs(b2) + Math.abs(c2) < Math.abs(a) + Math.abs(b) + Math.abs(cz)) { a = a2; b = b2; cz = c2; }
        return new float[] { (float) a, (float) b, (float) cz };
    }

    private static double wrap(double v) {
        while (v > Math.PI) v -= 2 * Math.PI;
        while (v < -Math.PI) v += 2 * Math.PI;
        return v;
    }

    /** The editor's rotation Ry·Rx·Rz as a 3×3 matrix. */
    static double[][] matrix(float xDeg, float yDeg, float zDeg) {
        double x = Math.toRadians(xDeg), y = Math.toRadians(yDeg), z = Math.toRadians(zDeg);
        double[][] rx = {{1, 0, 0}, {0, Math.cos(x), -Math.sin(x)}, {0, Math.sin(x), Math.cos(x)}};
        double[][] ry = {{Math.cos(y), 0, Math.sin(y)}, {0, 1, 0}, {-Math.sin(y), 0, Math.cos(y)}};
        double[][] rz = {{Math.cos(z), -Math.sin(z), 0}, {Math.sin(z), Math.cos(z), 0}, {0, 0, 1}};
        return mul(ry, mul(rx, rz));
    }

    private static double[][] mul(double[][] a, double[][] b) {
        double[][] r = new double[3][3];
        for (int i = 0; i < 3; i++) for (int j = 0; j < 3; j++) for (int k = 0; k < 3; k++) r[i][j] += a[i][k] * b[k][j];
        return r;
    }

    /**
     * Where the hand points (editor space, y up, front +z): an arm held up above the shoulder and
     * straight out in front, while the other arm hangs down, can read as a hateful salute. Such a
     * stand is never used, whatever the file says.
     */
    static boolean saluteLike(float[] arm, float[] other) {
        double[] d = hand(arm), o = hand(other);
        return d[1] > 0.5 && d[2] > 0.5 && Math.abs(d[0]) < 0.5 && o[1] < -0.5;
    }

    static double[] hand(float[] a) {
        double[][] r = matrix(a[0], a[1], a[2]);
        return new double[] { -r[0][1], -r[1][1], -r[2][1] }; // the arm hangs along -y
    }

    private static void set(ModelPart p, float[] r, float k) {
        p.xRot += (r[0] - p.xRot) * k; p.yRot += (r[1] - p.yRot) * k; p.zRot += (r[2] - p.zRot) * k;
    }

    private static float ease(float x) {
        if (x <= 0f) return 0f;
        if (x >= 1f) return 1f;
        return x * x * (3f - 2f * x);
    }
}
