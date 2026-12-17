package com.xenoorigin.xenion.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.resources.Identifier;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.util.HashMap;
import java.util.Map;

/**
 * Vampire gloves: leather over each hand, a flared cuff with red trim, a blood gem, small claws and
 * bat-wing tips, the same boxes as the launcher's Home (GloveModel.kt), on the same texture.
 * Their aura: red mist and sparks round the hands (dust particles: one per hand each tenth of a
 * second, now and then a spark) and three bats circling the player. All of it is drawn on your phone only.
 */
public final class Gloves {
    private Gloves() {}

    public static final Identifier TEXTURE = Identifier.fromNamespaceAndPath("xenion-client", "textures/cosmetic/gloves_vampire.png");

    public static boolean on() { return AqualisConfig.on("gloves"); }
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

    // ---- the aura ----

    private static final Map<Integer, Long> lastPuff = new HashMap<>();
    private static long lastSweep;

    /**
     * Puffs a little mist from one hand. [handPose] is the arm's pose after translateAndRotate:
     * its matrix takes the arm's space (in blocks) to the world, relative to the camera.
     */
    public static void puff(int id, boolean right, Matrix4f handPose) {
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (level == null || mc.isPaused()) return;
        long now = System.currentTimeMillis();
        int key = id * 2 + (right ? 0 : 1);
        Long last = lastPuff.get(key);
        if (last != null && now - last < 100) return;
        lastPuff.put(key, now);
        sweep(now);
        // the hand: about 8.5 px down the arm (out of 12), in the middle of it
        Vector3f p = handPose.transformPosition(new Vector3f(right ? -1f / 16f : 1f / 16f, 8.5f / 16f, 0f));
        var cam = mc.gameRenderer.getMainCamera().position();
        double x = cam.x + p.x, y = cam.y + p.y, z = cam.z + p.z;
        {
            double a = Math.random() * Math.PI * 2, r = 0.14 + Math.random() * 0.14;
            boolean dark = Math.random() < 0.3;
            level.addParticle(new DustParticleOptions(dark ? 0x46000E : 0xBE0E24, dark ? 0.9f : 0.7f),
                x + Math.cos(a) * r, y + (Math.random() - 0.5) * 0.3, z + Math.sin(a) * r, 0, 0.02, 0);
        }
        if (Math.random() < 0.25) level.addParticle(new DustParticleOptions(0xFF3C50, 0.35f), x, y, z, 0, 0.06, 0);
    }

    private static void sweep(long now) {
        if (now - lastSweep < 10_000) return;
        lastSweep = now;
        lastPuff.values().removeIf(t -> now - t > 10_000);
    }

    /**
     * Three bats circling the player, each two wings that flap. Drawn in the body's space (blocks,
     * y down, origin at the neck), so they turn with the player and look right from any side.
     */
    public static void bats(PoseStack.Pose p, VertexConsumer v, float seconds, int light) {
        for (int i = 0; i < 3; i++) {
            float a = seconds * (0.7f + 0.12f * i) + i * 2.1f;
            float r = (11.5f + 1.5f * i) / 16f;
            float y = (24f - (15f + 3f * i + 1.2f * (float) Math.sin(seconds * 2.3f + i))) / 16f;
            float cx = (float) Math.cos(a) * r, cz = (float) Math.sin(a) * r;
            // flying along the circle: forward is the tangent, the wings spread across it
            float fx = (float) -Math.sin(a), fz = (float) Math.cos(a);
            float sx = -fz, sz = fx;
            float span = (3f - 0.4f * i) / 16f, chord = (1.6f - 0.2f * i) / 16f;
            float flap = (float) Math.sin(seconds * 14f + i * 1.7f) * 0.9f;
            for (int side = -1; side <= 1; side += 2) {
                float ux = sx * side * span * (float) Math.cos(flap), uy = -span * (float) Math.sin(flap), uz = sz * side * span * (float) Math.cos(flap);
                float u0 = side < 0 ? 0f : 8f / 64f, u1 = side < 0 ? 8f / 64f : 16f / 64f;
                float tipU = side < 0 ? u0 : u1, rootU = side < 0 ? u1 : u0;
                vertex(p, v, cx + fx * chord, y, cz + fz * chord, rootU, 20f / 32f, light);
                vertex(p, v, cx + fx * chord + ux, y + uy, cz + fz * chord + uz, tipU, 20f / 32f, light);
                vertex(p, v, cx - fx * chord + ux, y + uy, cz - fz * chord + uz, tipU, 28f / 32f, light);
                vertex(p, v, cx - fx * chord, y, cz - fz * chord, rootU, 28f / 32f, light);
            }
        }
    }

    private static void vertex(PoseStack.Pose p, VertexConsumer v, float x, float y, float z, float u, float w, int light) {
        v.addVertex(p, x, y, z).setColor(0xFFFFFFFF).setUv(u, w).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(p, 0f, -1f, 0f);
    }
}
