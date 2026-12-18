package com.xenoorigin.xenion.client;

import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.resources.Identifier;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Shop items: Aqua Crown, Angel Halo and Dragon Wings, the same boxes as the launcher
 * (CosmeticModel.kt) on the same texture (cosmetics.png, 128×64, eight 32×32 swatches).
 * You wear the ones in the "wear" setting (the launcher writes only items the server says you own);
 * other Aqualis players show theirs when the player list has them (checked on the server).
 */
public final class Cosmetics {
    private Cosmetics() {}

    public static final Identifier TEXTURE = Identifier.fromNamespaceAndPath("xenion-client", "textures/cosmetic/cosmetics.png");
    public static final Set<String> ITEMS = Set.of("aqua_crown", "angel_halo", "dragon_wings");

    public enum Motion { NONE, SPIN, FLAP_RIGHT, FLAP_LEFT }

    /** Boxes that move together, in the attached part's own game space; [px,py,pz] is the pivot they move round. */
    public record Piece(boolean head, float px, float py, float pz, Motion motion, ModelPart part) {}

    private static Map<String, List<Piece>> pieces;

    /** Item ids from a "wear" value ("aqua_crown,dragon_wings"), only known ones. */
    public static Set<String> parse(String wear) {
        Set<String> out = new LinkedHashSet<>();
        if (wear == null) return out;
        for (String s : wear.split(",")) { s = s.trim(); if (ITEMS.contains(s) && out.size() < 4) out.add(s); }
        return out;
    }

    /** What you wear (from the launcher). */
    public static Set<String> mine() { return parse(AqualisConfig.str("wear", "")); }

    /** Entity id of another Aqualis player to what they wear (filled while their render state is built). */
    private static final Map<Integer, Set<String>> peerWear = new ConcurrentHashMap<>();

    public static void setPeer(int entityId, String wear) {
        Set<String> s = parse(wear);
        if (s.isEmpty()) peerWear.remove(entityId); else peerWear.put(entityId, s);
    }

    public static Set<String> peer(int entityId) { return peerWear.getOrDefault(entityId, Set.of()); }

    public static List<Piece> of(String item) {
        if (pieces == null) pieces = build();
        return pieces.getOrDefault(item, List.of());
    }

    // ---- the launcher's boxes: x, y, z, w, h, d, swatch (model px, y up from the feet, front +z, player's right = -x)

    private static final int CRYSTAL = 0, SILVER = 1, BLUE = 2, GOLD = 3, SCALES = 4, MEMBRANE = 5, BONE = 6;

    private static float[][] crown() {
        float y = 31.6f, h = 1.5f, top = y + h;
        return new float[][]{
            {-4.9f, y, 4.4f, 9.8f, h, 0.5f, SILVER}, {-4.9f, y, -4.9f, 9.8f, h, 0.5f, SILVER},
            {-4.9f, y, -4.4f, 0.5f, h, 8.8f, SILVER}, {4.4f, y, -4.4f, 0.5f, h, 8.8f, SILVER},
            {-0.6f, top, 4.3f, 1.2f, 2.6f, 0.6f, CRYSTAL},
            {-4.9f, top, 4.3f, 0.8f, 1.8f, 0.6f, CRYSTAL}, {4.1f, top, 4.3f, 0.8f, 1.8f, 0.6f, CRYSTAL},
            {-4.9f, top, -4.9f, 0.8f, 1.8f, 0.6f, CRYSTAL}, {4.1f, top, -4.9f, 0.8f, 1.8f, 0.6f, CRYSTAL},
            {-2.8f, top, 4.3f, 0.6f, 1.2f, 0.6f, CRYSTAL}, {2.2f, top, 4.3f, 0.6f, 1.2f, 0.6f, CRYSTAL},
            {-4.9f, top, -0.4f, 0.6f, 1.4f, 0.8f, CRYSTAL}, {4.3f, top, -0.4f, 0.6f, 1.4f, 0.8f, CRYSTAL},
            {-0.5f, top, -4.9f, 1f, 1.4f, 0.6f, CRYSTAL},
            {-0.55f, y + 0.25f, 4.9f, 1.1f, 1f, 0.3f, BLUE},
        };
    }

    private static float[][] halo() {
        float y = 35.2f, t = 0.6f, r = 3.6f;
        return new float[][]{
            {-r, y, r - t, 2 * r, t, t, GOLD}, {-r, y, -r, 2 * r, t, t, GOLD},
            {-r, y, -r + t, t, t, 2 * r - 2 * t, GOLD}, {r - t, y, -r + t, t, t, 2 * r - 2 * t, GOLD},
        };
    }

    private static float[][] wing() {
        float z = -3.2f, m = z + 0.2f;
        return new float[][]{
            {-5f, 21f, z, 4f, 1f, 0.7f, SCALES}, {-9f, 22f, z, 4f, 1f, 0.7f, SCALES},
            {-13f, 23f, z, 4f, 1f, 0.7f, SCALES}, {-16f, 24f, z, 3f, 1f, 0.7f, SCALES},
            {-5f, 14f, m, 4f, 7f, 0.3f, MEMBRANE}, {-9f, 13f, m, 4f, 9f, 0.3f, MEMBRANE},
            {-13f, 15f, m, 4f, 8f, 0.3f, MEMBRANE}, {-16f, 18f, m, 3f, 6f, 0.3f, MEMBRANE},
            {-17f, 24.3f, z, 1f, 1.8f, 0.7f, BONE},
        };
    }

    private static float[][] mirror(float[][] bits) {
        float[][] out = new float[bits.length][];
        for (int i = 0; i < bits.length; i++) { out[i] = bits[i].clone(); out[i][0] = -(bits[i][0] + bits[i][3]); }
        return out;
    }

    private static Map<String, List<Piece>> build() {
        Map<String, List<Piece>> m = new ConcurrentHashMap<>();
        m.put("aqua_crown", List.of(piece("crown", true, 0f, 24f, 0f, Motion.NONE, crown())));
        m.put("angel_halo", List.of(piece("halo", true, 0f, 35.5f, 0f, Motion.SPIN, halo())));
        List<Piece> wings = new ArrayList<>();
        wings.add(piece("wing_r", false, -1.5f, 21f, -2.6f, Motion.FLAP_RIGHT, wing()));
        wings.add(piece("wing_l", false, 1.5f, 21f, -2.6f, Motion.FLAP_LEFT, mirror(wing())));
        m.put("dragon_wings", wings);
        return m;
    }

    /**
     * Launcher space to the head's or body's game space: both have their pivot at the neck, 24 px up,
     * y down and front -z, so y' = 24 - y - h and z' = -(z + d).
     */
    private static Piece piece(String name, boolean head, float px, float py, float pz, Motion motion, float[][] bits) {
        MeshDefinition mesh = new MeshDefinition();
        CubeListBuilder b = CubeListBuilder.create();
        for (float[] c : bits) {
            int sw = (int) c[6];
            b.texOffs((sw % 4) * 32 + 1, (sw / 4) * 32 + 1).addBox(c[0], 24f - c[1] - c[4], -(c[2] + c[5]), c[3], c[4], c[5], CubeDeformation.NONE);
        }
        mesh.getRoot().addOrReplaceChild(name, b, PartPose.ZERO);
        ModelPart part = LayerDefinition.create(mesh, 128, 64).bakeRoot().getChild(name);
        return new Piece(head, px / 16f, (24f - py) / 16f, -pz / 16f, motion, part);
    }

    /**
     * The piece's own turn (degrees round the game's y axis) at [t] seconds. The launcher turns round
     * y up; the game's y points down, so the angle flips. Still with reduced motion.
     */
    public static float angle(Motion m, float t, boolean still) {
        return switch (m) {
            case NONE -> 0f;
            case SPIN -> still ? 0f : -((t * 40f) % 360f);
            case FLAP_RIGHT -> 22f + (still ? 0f : 12f * (float) Math.sin(t * 2.2));
            case FLAP_LEFT -> -(22f + (still ? 0f : 12f * (float) Math.sin(t * 2.2)));
        };
    }

    /** The halo bobs a little (blocks, game y down). */
    public static float bob(Motion m, float t, boolean still) {
        return m == Motion.SPIN && !still ? -0.35f / 16f * (float) Math.sin(t * 1.6) : 0f;
    }

    static String key(String name) { return name == null ? null : name.toLowerCase(Locale.ROOT); }
}
