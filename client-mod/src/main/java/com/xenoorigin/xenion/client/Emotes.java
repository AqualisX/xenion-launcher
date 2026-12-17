package com.xenoorigin.xenion.client;

import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.world.entity.player.Player;

import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Emotes: short moves of the player model (wave, dance, cheer, clap, bow, sit, point, shrug, facepalm).
 * Yours start from the launcher's emote wheel ("emote <id>"); other Aqualis players' come through the
 * launcher too ("pemote <name> <id>"). Only the drawing changes: nothing is sent to the game server,
 * and you can't move or hit anything with them. Moving ends an emote.
 */
public final class Emotes {
    public static final Set<String> IDS = Set.of("wave", "dance", "cheer", "clap", "bow", "sit", "point", "shrug", "facepalm");

    private record Play(String id, long start, double x, double z) {}

    private static volatile Play mine;
    private static final Map<String, Play> others = new ConcurrentHashMap<>();
    /** Entity id → [emote, seconds since it started], filled while render states are built. */
    private static final Map<Integer, Object[]> frame = new ConcurrentHashMap<>();
    private static CameraType cameraBefore;

    private Emotes() {}

    public static boolean on() { return AqualisConfig.on("emotes"); }

    static float length(String id) {
        switch (id) {
            case "dance": return 6f;
            case "sit": return 60f;
            case "shrug": return 1.8f;
            case "point": return 2.2f;
            default: return 2.5f;
        }
    }

    /** From the launcher: play one of yours. */
    public static void playMine(String id) {
        Minecraft mc = Minecraft.getInstance();
        if (!on() || !IDS.contains(id) || mc.player == null) return;
        mine = new Play(id, System.nanoTime(), mc.player.getX(), mc.player.getZ());
        if (mc.options.getCameraType().isFirstPerson()) {
            cameraBefore = mc.options.getCameraType();
            mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
        }
    }

    /** From the launcher: another Aqualis player's emote. */
    public static void playFor(String name, String id) {
        if (!on() || !IDS.contains(id) || name == null || !name.matches("[A-Za-z0-9_]{1,16}")) return;
        if (others.size() > 200) others.clear();
        others.put(name.toLowerCase(Locale.ROOT), new Play(id, System.nanoTime(), Double.NaN, Double.NaN));
    }

    /** Every frame: end your emote when it's over or you move, and give the camera back. */
    public static void tick() {
        Play p = mine;
        Minecraft mc = Minecraft.getInstance();
        if (p == null || mc.player == null) return;
        double dx = mc.player.getX() - p.x, dz = mc.player.getZ() - p.z;
        float t = (System.nanoTime() - p.start) / 1e9f;
        if (t > length(p.id) || dx * dx + dz * dz > 0.09 || !on()) stopMine();
    }

    public static void stopMine() {
        mine = null;
        Minecraft mc = Minecraft.getInstance();
        if (cameraBefore != null && mc.options.getCameraType() == CameraType.THIRD_PERSON_BACK) mc.options.setCameraType(cameraBefore);
        cameraBefore = null;
    }

    /** While the render state is built: which emote (if any) this player shows this frame. */
    public static void bind(Player p, int entityId, boolean isMine) {
        frame.remove(entityId);
        if (!on()) return;
        Play play;
        if (isMine) play = mine;
        else {
            String key = p.getGameProfile().name().toLowerCase(Locale.ROOT);
            play = others.get(key);
            if (play == null) return;
            if (Double.isNaN(play.x)) { play = new Play(play.id, play.start, p.getX(), p.getZ()); others.put(key, play); }
            double dx = p.getX() - play.x, dz = p.getZ() - play.z;
            float t = (System.nanoTime() - play.start) / 1e9f;
            if (t > length(play.id) || dx * dx + dz * dz > 0.09) { others.remove(key); return; }
        }
        if (play == null || p.isPassenger()) return;
        frame.put(entityId, new Object[] { play.id, (System.nanoTime() - play.start) / 1e9f });
        if (frame.size() > 256) frame.clear();
    }

    /** Whether this player shows an emote this frame (set by {@link #bind}). */
    public static boolean active(int entityId) { return frame.containsKey(entityId); }

    /**
     * After the game posed the model: bend it into the emote. Each move has a short wind-up,
     * settles with a little spring, keeps breathing while it holds, and the head follows the hands.
     */
    public static void pose(PlayerModel m, int entityId) {
        Object[] f = frame.get(entityId);
        if (f == null) return;
        String id = (String) f[0];
        float t = (Float) f[1];
        float len = length(id);
        // in with a springy settle, out smoothly
        float in = spring(t, 0.32f), out = id.equals("sit") || id.equals("dance") ? 1f : ease((len - t) / 0.3f);
        float k = in * out;
        if (k <= 0f) return;
        ModelPart head = m.head, body = m.body, ra = m.rightArm, la = m.leftArm, rl = m.rightLeg, ll = m.leftLeg;
        float breathe = (float) Math.sin(t * 2.6f);
        switch (id) {
            case "wave": {
                // A friendly hello: the arm goes up OUT TO THE SIDE (never straight up in front,
                // which reads as a salute) and swings side to side like a windscreen wiper,
                // two rounds of waves with a little rest between them.
                float up = spring(t, 0.3f);
                float burst = t < 1.15f ? 1f : t < 1.35f ? 0.35f : 1f;
                float w = (float) Math.sin((t - 0.2f) * 11f) * clamp01((t - 0.2f) * 5f) * burst;
                to(ra, -0.12f - 0.08f * w, 0.1f, 1.6f + 0.95f * up + 0.32f * w, k);
                to(la, 0.06f, 0f, -0.1f - 0.03f * breathe, k);
                body.zRot += (-0.07f - 0.02f * w) * k;
                body.yRot += -0.1f * k;
                to(rl, 0f, 0f, 0.04f, k);
                to(ll, 0f, 0f, -0.08f, k);
                head.zRot += (0.12f + 0.05f * w) * k; head.yRot += -0.2f * k;
                head.xRot = lerp(head.xRot, -0.08f, k);
                break;
            }
            case "cheer": {
                // crouch, jump with both arms flying up, then pump the right fist to the beat
                float crouch = t < 0.22f ? (float) Math.sin(t / 0.22f * Math.PI) : 0f;
                float air = t >= 0.22f && t < 0.72f ? (float) Math.sin((t - 0.22f) / 0.5f * Math.PI) : 0f;
                float pump = t > 0.72f ? (float) Math.abs(Math.sin((t - 0.72f) * 7f)) : 0f;
                m.root().y += (1.6f * crouch - 4.5f * air) * k;
                float pumpL = t > 0.72f ? (float) Math.abs(Math.sin((t - 0.72f) * 7f + 1.57f)) : 0f;
                // both arms up through the sides into a wide V, fists pumping in turn
                float lift = spring(t, 0.3f);
                to(ra, -0.15f, 0f, 1.2f + 1.35f * lift - 0.2f * pump + 0.1f * air, k);
                to(la, -0.15f, 0f, -1.2f - 1.35f * lift + 0.2f * pumpL - 0.1f * air - 0.5f * crouch, k);
                to(rl, 0.25f * air, 0f, 0.06f + 0.1f * air, k);
                to(ll, -0.3f * air, 0f, -0.06f - 0.1f * air, k);
                head.xRot = lerp(head.xRot, -0.35f - 0.15f * air + 0.1f * crouch, k);
                break;
            }
            case "clap": {
                // quick snaps together, a slower open, and a little bounce on each clap
                float c = (float) ((t * 2.4f) % 1f);
                float shut = c < 0.22f ? ease(c / 0.22f) : 1f - ease((c - 0.22f) / 0.78f);
                float hit = c < 0.3f ? 1f - c / 0.3f : 0f;
                to(ra, -1.25f - 0.1f * hit, -0.55f + 0.47f * shut, 0f, k);
                to(la, -1.25f - 0.1f * hit, 0.55f - 0.47f * shut, 0f, k);
                m.root().y += 0.6f * hit * k;
                to(rl, -0.08f * hit, 0f, 0.03f, k);
                to(ll, -0.08f * hit, 0f, -0.03f, k);
                head.xRot = lerp(head.xRot, 0.05f + 0.08f * hit, k);
                head.zRot += 0.05f * breathe * k;
                break;
            }
            case "bow": {
                // hand to chest, bend from the hips, hold, then rise with a little lift
                float a = 0.75f * (t < 0.35f ? 0f : t < 1.0f ? ease((t - 0.35f) / 0.65f) : t < 1.7f ? 1f : 1f - spring(t - 1.7f, 0.45f));
                bendAtHips(m, a * k);
                to(ra, -1.05f + a, -0.75f, 0.1f, k);
                to(la, 0.6f + a * 0.6f, 0.35f, -0.05f, k);
                to(rl, 0f, 0f, 0.02f, k);
                to(ll, 0f, 0f, -0.02f, k);
                head.xRot = lerp(head.xRot, a * 0.4f, k) + a * k;
                break;
            }
            case "sit": {
                // sit down, hands on knees, breathe, and look around now and then
                float down = ease(t / 0.55f);
                m.root().y += 10f * down * k + 0.15f * breathe * k;
                to(rl, -1.48f, 0.18f, 0.05f, k * down);
                to(ll, -1.48f, -0.18f, -0.05f, k * down);
                to(ra, -0.95f + 0.03f * breathe, -0.12f, 0.04f, k);
                to(la, -0.95f + 0.03f * breathe, 0.12f, -0.04f, k);
                body.xRot += (0.06f + 0.02f * breathe) * k;
                float look = (float) Math.sin(t * 0.45f) * ease((float) Math.sin(t * 0.21f));
                head.yRot = lerp(head.yRot, 0.55f * look, k * 0.8f);
                head.xRot = lerp(head.xRot, 0.05f + 0.04f * breathe, k * 0.6f);
                break;
            }
            case "point": {
                // "Look over there!": lean in, the arm snaps out a little to the side at about
                // shoulder height (never above, so it can't look like a salute), taps the air
                // twice, other hand on the hip.
                float back = t < 0.14f ? (float) Math.sin(t / 0.14f * Math.PI) : 0f;
                float tap = t > 0.35f && t < 1.15f ? (float) Math.abs(Math.sin((t - 0.35f) * Math.PI * 2.5f)) : 0f;
                float aim = Math.max(-0.2f, Math.min(0.3f, head.xRot));
                float yaw = Math.max(-0.7f, Math.min(0.5f, head.yRot));
                to(ra, -1.5f + aim + 0.35f * back + 0.12f * tap, yaw - 0.28f, 0.06f, k);
                to(la, 0.15f, 0f, -0.6f, k);
                body.yRot += (yaw * 0.3f - 0.06f) * k;
                body.xRot += (0.06f + 0.03f * tap) * k;
                to(rl, 0f, 0f, 0.03f, k);
                to(ll, -0.12f, 0f, -0.04f, k);
                head.zRot += 0.04f * breathe * k;
                break;
            }
            case "shrug": {
                // shoulders up with a bounce, palms out, head tilts, then everything drops
                float up = t < 0.25f ? spring(t, 0.25f) : t < 1.25f ? 1f : 1f - ease((t - 1.25f) / 0.4f);
                to(ra, -0.45f, 0.2f, 0.65f, k);
                to(la, -0.45f, -0.2f, -0.65f, k);
                ra.y -= 1.8f * up * k; la.y -= 1.8f * up * k;
                head.y += 0.6f * up * k;
                head.zRot += 0.2f * up * k;
                head.xRot = lerp(head.xRot, -0.1f * up, k);
                body.zRot += 0.03f * up * k;
                break;
            }
            case "facepalm": {
                // the hand comes up to the face, the head drops into it, then a slow head shake
                float reach = ease(t / 0.35f);
                float hit = t > 0.3f && t < 0.6f ? (float) Math.sin((t - 0.3f) / 0.3f * Math.PI) : 0f;
                float shake = t > 0.6f ? (float) Math.sin((t - 0.6f) * 6f) * decay(t - 0.6f, len - 0.6f, 0.2f) : 0f;
                to(ra, -1.95f + 0.12f * hit, 0f, -0.62f, k * reach); // hand in to the forehead
                to(la, 0.12f, 0f, -0.05f, k);
                la.y += 0.6f * reach * k;
                head.xRot = lerp(head.xRot, 0.5f + 0.12f * hit, k * reach);
                head.yRot += 0.16f * shake * k;
                body.xRot += 0.08f * reach * k;
                m.root().y += 0.4f * reach * k;
                break;
            }
            case "dance": {
                // two beats a second; every four beats switch between stepping with pumping arms
                // and arms up swaying side to side
                float beat = t * 2f;
                float ph = (float) (beat % 1f);
                float bounce = (float) Math.pow(Math.sin(ph * Math.PI), 2);
                float side = (float) Math.sin(beat * Math.PI);
                float c8 = (float) (beat % 8f);
                float u = c8 < 4f ? ease((c8 - 3.7f) / 0.3f) : 1f - ease((c8 - 7.7f) / 0.3f); // 0 = stepping, 1 = arms up
                m.root().y += (0.9f * bounce - 0.3f) * k;
                m.root().x += 0.9f * side * k;
                body.yRot += 0.28f * side * k;
                body.zRot += -0.06f * side * k;
                // arms-up phase: up through the sides into a V that sways with the beat
                to(ra, lerp(-1.1f - 0.7f * Math.max(0f, side), -0.15f, u), 0f, lerp(0.35f, 2.45f + 0.3f * side, u), k);
                to(la, lerp(-1.1f - 0.7f * Math.max(0f, -side), -0.15f, u), 0f, lerp(-0.35f, -2.45f + 0.3f * side, u), k);
                to(rl, -0.45f * Math.max(0f, side) * bounce, 0f, 0.06f, k);
                to(ll, -0.45f * Math.max(0f, -side) * bounce, 0f, -0.06f, k);
                head.xRot = lerp(head.xRot, 0.12f * bounce - 0.05f, k);
                head.zRot += -0.14f * side * k;
                break;
            }
            default: break;
        }
        if (!id.equals("facepalm")) noSalute(ra, la);
    }

    /**
     * Safety net for every emote: one arm held straight up in front of the body, with the other
     * arm down, can read as a hateful salute. If a pose ever ends up like that, swing the raised
     * arm out to the side so it reads as a wave instead.
     */
    static void noSalute(ModelPart right, ModelPart left) {
        boolean rUp = raisedInFront(right), lUp = raisedInFront(left);
        boolean rHigh = right.xRot < -1.9f, lHigh = left.xRot < -1.9f;
        if (rUp && !lHigh) outToSide(right, 1f);
        if (lUp && !rHigh) outToSide(left, -1f);
    }

    /** Above the shoulder and pointing forward rather than out to the side. */
    static boolean raisedInFront(ModelPart arm) {
        return arm.xRot < -1.75f && Math.abs(arm.zRot) < 1.0f;
    }

    private static void outToSide(ModelPart arm, float side) {
        float lift = Math.min(1f, (-arm.xRot - 1.57f) / 1.57f); // how high it was
        arm.xRot = -0.15f;
        arm.zRot = side * (1.65f + 0.9f * lift);
    }

    /** Bends the upper body forward by [a] radians around the hips, carrying head and arms along. */
    private static void bendAtHips(PlayerModel m, float a) {
        float cy = 12f - 12f * (float) Math.cos(a), cz = -12f * (float) Math.sin(a);
        m.body.xRot += a; m.body.y += cy; m.body.z += cz;
        m.head.y += cy; m.head.z += cz;
        float sy = cy + 2f * (float) Math.cos(a) - 2f, sz = cz + 2f * (float) Math.sin(a);
        m.rightArm.y += sy; m.rightArm.z += sz;
        m.leftArm.y += sy; m.leftArm.z += sz;
    }

    private static void to(ModelPart p, float x, float y, float z, float k) {
        p.xRot = lerp(p.xRot, x, k); p.yRot = lerp(p.yRot, y, k); p.zRot = lerp(p.zRot, z, k);
    }

    private static float lerp(float a, float b, float k) { return a + (b - a) * k; }

    private static float clamp01(float x) { return Math.max(0f, Math.min(1f, x)); }

    private static float ease(float x) {
        if (x <= 0f) return 0f;
        if (x >= 1f) return 1f;
        return x * x * (3f - 2f * x);
    }

    /** 0 → 1 over about [time] seconds, going a little past 1 and settling back (a damped spring). */
    static float spring(float t, float time) {
        if (t <= 0f) return 0f;
        float x = t / time;
        return 1f - (float) (Math.exp(-4.2f * x) * Math.cos(5.2f * x));
    }

    /** 1 at the start, easing to [floor] by the end: motion that tires out. */
    private static float decay(float t, float len, float floor) {
        return floor + (1f - floor) * (1f - clamp01(t / Math.max(0.01f, len)));
    }
}
