package com.xenoorigin.xenion.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.particles.DustParticleOptions;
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
 * The vampire wings from the Shop: the same boxes as the launcher (vampire_wings.txt, made by
 * tools/make-vampire-wings.py) on the same texture. You wear them when the launcher says you own them
 * ("wings" = 1); other Aqualis players show theirs when the player list says they own them.
 * They beat slowly, spread wide while flying or falling, and fold back while sprinting.
 * A faint red mist drifts off them on each beat ("wings_mist").
 */
public final class Wings {
    private Wings() {}

    public static final String ITEM = "vampire_wings";
    public static final Identifier TEXTURE = Identifier.fromNamespaceAndPath("xenion-client", "textures/cosmetic/wings_vampire.png");
    private static final String MODEL = "/assets/xenion-client/cosmetic/vampire_wings.txt";
    static final long START = System.nanoTime();
    /** One beat: 2.2 radians a second, about 2.9 seconds. */
    static final float BEAT = 2.2f;

    /** One wing, in the body's own game space; [px,py,pz] (blocks) is the point it swings round. */
    public record Piece(boolean right, float px, float py, float pz, ModelPart part) {}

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

    // ---- how open the wings are, per player (entity id), eased so changes look smooth ----

    /** Spread: flying or falling; fold: sprinting; otherwise resting. */
    public enum Mode { REST, SPREAD, FOLD }

    private static final class State { float sweep = 22f, swing = 12f; long at = System.nanoTime(); Mode mode = Mode.REST; boolean on; }
    private static final Map<Integer, State> states = new ConcurrentHashMap<>();

    /** Called while the player's render state is built (see AvatarRendererMixin). */
    public static void update(Player p, int id) {
        boolean on = wears(p) && !p.isInvisible() && !p.isSpectator();
        if (!on) { states.remove(id); return; }
        State s = states.computeIfAbsent(id, k -> new State());
        s.on = true;
        s.mode = mode(p.isFallFlying() || p.getAbilities().flying, !p.onGround() && p.getDeltaMovement().y < -0.35, p.isSprinting());
        if (states.size() > 256) states.keySet().removeIf(k -> k != id);
    }

    public static Mode mode(boolean flying, boolean falling, boolean sprinting) {
        if (flying || falling) return Mode.SPREAD;
        if (sprinting) return Mode.FOLD;
        return Mode.REST;
    }

    public static boolean on(int id) { State s = states.get(id); return s != null && s.on; }

    /** Swept back this many degrees (centre) and beating this much either way, for each mode. */
    static float targetSweep(Mode m) { return m == Mode.SPREAD ? 6f : m == Mode.FOLD ? 62f : 22f; }
    static float targetSwing(Mode m) { return m == Mode.SPREAD ? 14f : m == Mode.FOLD ? 3f : 12f; }

    /** How far back the wings sweep right now (degrees), eased toward the mode's. */
    public static float sweep(int id) {
        State s = states.get(id);
        if (s == null) return 22f;
        long now = System.nanoTime();
        float dt = Math.min(0.1f, (now - s.at) / 1e9f);
        s.at = now;
        float k = 1f - (float) Math.exp(-dt * 6f);
        s.sweep += (targetSweep(s.mode) - s.sweep) * k;
        s.swing += (targetSwing(s.mode) - s.swing) * k;
        float t = (now - START) / 1e9f;
        return s.sweep + s.swing * (float) Math.sin(t * BEAT);
    }

    /**
     * The wing's turn round the game's y axis. The launcher turns the right wing by -sweep round y up;
     * the game's y points down, so here it is +sweep for the right wing and -sweep for the left.
     */
    public static float angle(boolean right, float sweep) { return right ? sweep : -sweep; }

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
        MeshDefinition mesh = null;
        PartDefinition root = null;
        boolean right = false;
        float px = 0, py = 0, pz = 0;
        int n = 0;
        for (String[] p : lines) {
            try {
                switch (p[0]) {
                    case "piece" -> {
                        if (p.length < 9 || !ITEM.equals(p[1])) { mesh = null; continue; }
                        if (mesh != null) out.add(bake(mesh, right, px, py, pz));
                        mesh = new MeshDefinition();
                        root = mesh.getRoot().addOrReplaceChild("wing", CubeListBuilder.create(), PartPose.ZERO);
                        right = "FLAP_RIGHT".equals(p[3]);
                        px = Float.parseFloat(p[6]); py = Float.parseFloat(p[7]); pz = Float.parseFloat(p[8]);
                    }
                    case "box" -> {
                        if (root == null || p.length < 8) continue;
                        float x = f(p[1]), y = f(p[2]), z = f(p[3]), w = f(p[4]), h = f(p[5]), d = f(p[6]);
                        int sw = Integer.parseInt(p[7]);
                        root.addOrReplaceChild("b" + n++, CubeListBuilder.create().texOffs(u(sw), v(sw))
                            .addBox(x, 24f - y - h, -(z + d), w, h, d, CubeDeformation.NONE), PartPose.ZERO);
                    }
                    case "bone" -> {
                        if (root == null || p.length < 9) continue;
                        float ox = f(p[1]), oy = f(p[2]), z = f(p[3]), len = f(p[4]), t = f(p[5]), d = f(p[6]), deg = f(p[7]);
                        int sw = Integer.parseInt(p[8]);
                        root.addOrReplaceChild("b" + n++, CubeListBuilder.create().texOffs(u(sw), v(sw))
                                .addBox(0f, -t / 2f, -d, len, t, d, CubeDeformation.NONE),
                            PartPose.offsetAndRotation(ox, 24f - oy, -z, 0f, 0f, (float) Math.toRadians(-deg)));
                    }
                    default -> { }
                }
            } catch (NumberFormatException ignored) { }
        }
        if (mesh != null) out.add(bake(mesh, right, px, py, pz));
        return out;
    }

    private static float f(String s) { return Float.parseFloat(s); }
    private static int u(int swatch) { return (swatch % 4) * 32 + 1; }
    private static int v(int swatch) { return (swatch / 4) * 32 + 1; }

    private static Piece bake(MeshDefinition mesh, boolean right, float px, float py, float pz) {
        ModelPart part = LayerDefinition.create(mesh, 128, 64).bakeRoot().getChild("wing");
        return new Piece(right, px / 16f, (24f - py) / 16f, -pz / 16f, part);
    }

    // ---- the red mist: a few faint drops off each wing tip once a beat (made on your phone only) ----

    private static long lastBeat = -1;

    /** Every frame (see GuiMixin): once a beat, mist off every player near you who wears the wings. */
    public static void tick() {
        Minecraft mc = Minecraft.getInstance();
        ClientLevel l = mc.level;
        if (l == null || mc.player == null || !mist()) return;
        float t = (System.nanoTime() - START) / 1e9f;
        long beat = (long) Math.floor((t * BEAT - Math.PI / 2) / (2 * Math.PI)); // just after the wings sweep furthest forward
        if (beat == lastBeat) return;
        lastBeat = beat;
        java.util.Random rnd = new java.util.Random();
        for (Player p : l.players()) {
            if (p.distanceToSqr(mc.player) > 48 * 48 || p.isInvisible() || p.isSpectator() || !wears(p)) continue;
            if (p == mc.player && mc.options.getCameraType().isFirstPerson()) continue;
            double yaw = Math.toRadians(p.yBodyRot);
            double bx = -Math.sin(yaw), bz = Math.cos(yaw);   // forward
            double sx = Math.cos(yaw), sz = Math.sin(yaw);    // to the left
            double h = p.getY() + (p.isCrouching() ? 1.0 : 1.3);
            for (int side = -1; side <= 1; side += 2) {
                for (int i = 0; i < 2; i++) {
                    double reach = 0.6 + rnd.nextDouble() * 0.7;
                    double x = p.getX() + sx * side * reach - bx * 0.35, z = p.getZ() + sz * side * reach - bz * 0.35;
                    l.addParticle(new DustParticleOptions(0x8E1424, 0.5f + rnd.nextFloat() * 0.25f),
                        x, h - rnd.nextDouble() * 0.5, z, 0, -0.02, 0);
                }
            }
        }
    }
}
