package com.xenoorigin.xenion.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import org.joml.Vector3f;


/**
 * Vampire gloves: leather over each hand, a flared cuff with red trim, a blood gem, small claws and
 * bat-wing tips, the same boxes as the launcher's Home (GloveModel.kt), on the same texture.
 * Their aura is the same as on Home ({@link GloveAura}): soft red mist and sparks round the hands
 * and three bats circling the player. Other Aqualis players who share theirs (the player list) show them too.
 */
public final class Gloves {
    private Gloves() {}

    public static final Identifier TEXTURE = Identifier.fromNamespaceAndPath("xenion-client", "textures/cosmetic/gloves_vampire.png");

    public static boolean on() { return AqualisConfig.on("gloves"); }

    /** What other Aqualis players can wear: gloves with their aura, or plain. */
    public static final java.util.Set<String> KINDS = java.util.Set.of("vampire", "vampire_plain");

    /** Entity id of another Aqualis player to their gloves (filled while their render state is built). */
    private static final java.util.Map<Integer, String> peerGloves = new java.util.concurrent.ConcurrentHashMap<>();

    public static void setPeer(int entityId, String kind) {
        if (kind == null || !KINDS.contains(kind)) peerGloves.remove(entityId); else peerGloves.put(entityId, kind);
    }

    /** Another player's gloves kind, or null. */
    public static String peer(int entityId) { return peerGloves.get(entityId); }
    public static boolean aura() { return !"off".equals(AqualisConfig.str("gloves_aura", "on")); }

    // [right, left] for classic (4 px) and slim (3 px) arms, built once
    private static ModelPart[] classic, slim;

    /** The glove for one arm, in that arm's own space (draw it after arm.translateAndRotate). */
    public static ModelPart part(boolean right, boolean slimArms) {
        if (classic == null) { classic = build(4f); slim = build(3f); }
        return (slimArms ? slim : classic)[right ? 0 : 1];
    }

    /**
     * The launcher's boxes (model pixels, y up, front +z, right arm) turned into the arm's own space
     * in the game (y down, front -z, pivot at the shoulder). For the right arm x + 5, for the left
     * x - 5, and y' = 22 - y - h, z' = -(z + d): the same for classic and slim arms.
     */
    private static ModelPart[] build(float aw) {
        float outer = -4f - aw;
        float[][] bits = {
            // x, y, z, w, h, d, u, v, grow, growY
            {outer, 12f, -2f, aw, 5f, 4f, 0, 0, 0.45f, 0.3f},       // the glove
            {outer, 16.5f, -2f, aw, 2f, 4f, 0, 10, 0.8f, 0f},        // the cuff
            {outer, 16.35f, -2f, aw, 0.3f, 4f, 36, 0, 0.88f, 0f},    // crimson trim round its bottom
            {outer, 18.3f, -2f, aw, 0.25f, 4f, 32, 0, 0.88f, 0f},    // red trim round its top
            {outer - 0.85f, 13.3f, -0.6f, 0.5f, 1.2f, 1.2f, 20, 0, 0f, 0f}, // the gem
            {outer + 1.2f, 11f, -1.55f, 0.6f, 1.1f, 0.5f, 24, 0, 0f, 0f},   // claws
            {outer + 1.2f, 11f, -0.25f, 0.6f, 1.1f, 0.5f, 24, 0, 0f, 0f},
            {outer + 1.2f, 11f, 1.05f, 0.6f, 1.1f, 0.5f, 24, 0, 0f, 0f},
            {outer - 1.15f, 17.2f, -1.6f, 0.45f, 1.4f, 1f, 28, 0, 0f, 0f},  // bat-wing tips
            {outer - 1.15f, 18.6f, -1.6f, 0.45f, 0.5f, 1f, 32, 0, 0f, 0f},
            {outer - 1.15f, 17.2f, 0.6f, 0.45f, 1.4f, 1f, 28, 0, 0f, 0f},
            {outer - 1.15f, 18.6f, 0.6f, 0.45f, 0.5f, 1f, 32, 0, 0f, 0f},
        };
        MeshDefinition mesh = new MeshDefinition();
        CubeListBuilder right = CubeListBuilder.create(), left = CubeListBuilder.create();
        for (float[] b : bits) {
            float x = b[0], y = b[1], z = b[2], w = b[3], h = b[4], d = b[5];
            CubeDeformation grow = new CubeDeformation(b[8], b[9], b[8]);
            float ly = 22f - y - h, lz = -(z + d);
            right.texOffs((int) b[6], (int) b[7]).addBox(x + 5f, ly, lz, w, h, d, grow);
            float mx = -(x + w); // the left arm's box is the right one mirrored
            left.texOffs((int) b[6], (int) b[7]).addBox(mx - 5f, ly, lz, w, h, d, grow);
        }
        mesh.getRoot().addOrReplaceChild("right", right, PartPose.ZERO);
        mesh.getRoot().addOrReplaceChild("left", left, PartPose.ZERO);
        ModelPart root = LayerDefinition.create(mesh, 64, 32).bakeRoot();
        return new ModelPart[]{root.getChild("right"), root.getChild("left")};
    }

    // ---- the aura: the launcher's Home aura (GloveAura), drawn as quads that face the camera ----

    /** A point in the launcher's arm space (model px, y up, front +z) to the game's arm space (blocks). */
    static Vector3f armPoint(GloveAura.Bit b) {
        float x = b.arm() == 1 ? b.x() + 5f : b.x() - 5f;
        return new Vector3f(x / 16f, (22f - b.y()) / 16f, -b.z() / 16f);
    }

    /** A point round the body (model px, y up from the feet) to the game's model space (blocks, y down from the neck). */
    static Vector3f bodyPoint(GloveAura.Bit b) {
        return new Vector3f(b.x() / 16f, (24f - b.y()) / 16f, -b.z() / 16f);
    }

    /**
     * One aura bit, centred at [c] (camera-relative world), drawn flat to the camera. [left]/[up]
     * are the camera's directions; sizes are model pixels, so a bat is 2 × its size wide.
     */
    static void quad(PoseStack.Pose p, VertexConsumer v, GloveAura.Bit b, Vector3f c, Vector3f left, Vector3f up, Vector3f toCam) {
        boolean bat = b.kind() == GloveAura.Kind.BAT;
        float hw = (bat ? b.size() * 2f : b.size()) / 16f, hh = b.size() / 16f;
        float u0, u1, v0, v1;
        if (bat) { u0 = b.frame() * 16f / 64f; u1 = (b.frame() + 1) * 16f / 64f; v0 = 20f / 32f; v1 = 28f / 32f; }
        else if (b.kind() == GloveAura.Kind.SPARK) { u0 = 40.5f / 64f; u1 = 43.5f / 64f; v0 = 0.5f / 32f; v1 = 3.5f / 32f; }
        else { u0 = 48f / 64f; u1 = 1f; v0 = 16f / 32f; v1 = 1f; }
        int col = bat ? 0xFFFFFFFF : argb(b);
        // right = -left; corners: top-left, top-right, bottom-right, bottom-left
        corner(p, v, c, left, up, hw, hh, u0, v0, col, toCam);
        corner(p, v, c, left, up, -hw, hh, u1, v0, col, toCam);
        corner(p, v, c, left, up, -hw, -hh, u1, v1, col, toCam);
        corner(p, v, c, left, up, hw, -hh, u0, v1, col, toCam);
    }

    /**
     * Mist and sparks are blended over the picture (not added as light like on Home's dark
     * background), a little stronger, so they show in daylight too.
     */
    private static int argb(GloveAura.Bit b) {
        float a = Math.max(0f, Math.min(1f, b.a() * 1.5f));
        return ((int) (a * 255) << 24) | ((int) (b.r() * 255) << 16) | ((int) (b.g() * 255) << 8) | (int) (b.b() * 255);
    }

    private static void corner(PoseStack.Pose p, VertexConsumer v, Vector3f c, Vector3f left, Vector3f up, float l, float u,
                               float tu, float tv, int col, Vector3f n) {
        v.addVertex(p, c.x + left.x * l + up.x * u, c.y + left.y * l + up.y * u, c.z + left.z * l + up.z * u)
            .setColor(col).setUv(tu, tv).setOverlay(OverlayTexture.NO_OVERLAY).setLight(0xF000F0).setNormal(p, n.x, n.y, n.z);
    }

    private static void vertex(PoseStack.Pose p, VertexConsumer v, float x, float y, float z, float u, float w, int light) {
        v.addVertex(p, x, y, z).setColor(0xFFFFFFFF).setUv(u, w).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(p, 0f, -1f, 0f);
    }
}
