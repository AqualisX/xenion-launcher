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

    /** After the game posed the model: bend it into the emote. */
    public static void pose(PlayerModel m, int entityId) {
        Object[] f = frame.get(entityId);
        if (f == null) return;
        String id = (String) f[0];
        float t = (Float) f[1];
        float len = length(id);
        float k = id.equals("sit") || id.equals("dance") ? ease(t / 0.25f) : Math.min(ease(t / 0.2f), ease((len - t) / 0.25f));
        if (k <= 0f) return;
        ModelPart head = m.head, body = m.body, ra = m.rightArm, la = m.leftArm, rl = m.rightLeg, ll = m.leftLeg;
        float s;
        switch (id) {
            case "wave":
                s = (float) Math.sin(t * 9f);
                to(ra, -2.75f, 0f, 0.35f + 0.35f * s, k);
                head.zRot += 0.06f * s * k;
                break;
            case "cheer": {
                float hop = (float) Math.abs(Math.sin(t * 5.5f));
                to(ra, -2.95f, 0f, 0.25f + 0.1f * hop, k);
                to(la, -2.95f, 0f, -0.25f - 0.1f * hop, k);
                m.root().y -= 2.5f * hop * k;
                head.xRot = lerp(head.xRot, -0.3f, k);
                break;
            }
            case "clap": {
                float open = (float) (Math.sin(t * 13f) + 1) / 2f;
                to(ra, -1.25f, -0.45f + 0.3f * open, 0f, k);
                to(la, -1.25f, 0.45f - 0.3f * open, 0f, k);
                break;
            }
            case "bow":
                body.xRot += 0.5f * k; body.y += 3.2f * k;
                head.y += 4.2f * k; head.xRot = lerp(head.xRot, 0.7f, k);
                ra.y += 3.2f * k; la.y += 3.2f * k;
                to(ra, -0.9f, -0.5f, 0f, k);
                la.xRot += 0.4f * k;
                rl.z += 4f * k; ll.z += 4f * k;
                break;
            case "sit":
                m.root().y += 10f * k;
                to(rl, -1.45f, 0.1f, 0.07f, k);
                to(ll, -1.45f, -0.1f, -0.07f, k);
                to(ra, -0.35f, 0f, 0.05f, k);
                to(la, -0.35f, 0f, -0.05f, k);
                break;
            case "point":
                to(ra, -1.55f + head.xRot, head.yRot - 0.1f, 0f, k);
                break;
            case "shrug":
                s = (float) Math.sin(Math.min(1f, t / 0.5f) * Math.PI / 2);
                to(ra, -0.35f, 0f, 0.6f, k);
                to(la, -0.35f, 0f, -0.6f, k);
                ra.y -= 1.5f * s * k; la.y -= 1.5f * s * k;
                head.zRot += 0.15f * s * k;
                break;
            case "facepalm":
                to(ra, -2.2f, 0.55f, 0f, k);
                head.xRot = lerp(head.xRot, 0.35f, k);
                head.yRot += 0.12f * (float) Math.sin(t * 7f) * k;
                break;
            case "dance": {
                float b = t * 6f;
                s = (float) Math.sin(b);
                float c = (float) Math.cos(b);
                body.yRot += 0.3f * s * k;
                to(ra, -2.4f + 0.6f * s, 0f, 0.4f, k);
                to(la, -0.4f - 0.6f * s, 0f, -0.4f + 0.3f * c, k);
                to(rl, 0.35f * s, 0f, 0.05f, k);
                to(ll, -0.35f * s, 0f, -0.05f, k);
                m.root().y -= 1.2f * Math.abs(c) * k;
                head.zRot += 0.15f * c * k;
                break;
            }
            default: break;
        }
    }

    private static void to(ModelPart p, float x, float y, float z, float k) {
        p.xRot = lerp(p.xRot, x, k); p.yRot = lerp(p.yRot, y, k); p.zRot = lerp(p.zRot, z, k);
    }

    private static float lerp(float a, float b, float k) { return a + (b - a) * k; }

    private static float ease(float x) {
        if (x <= 0f) return 0f;
        if (x >= 1f) return 1f;
        return x * x * (3f - 2f * x);
    }
}
