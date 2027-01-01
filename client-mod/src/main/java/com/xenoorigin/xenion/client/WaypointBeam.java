package com.xenoorigin.xenion.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.joml.Vector3f;

import java.util.List;

/**
 * The light of a waypoint, in the world: hills, trees and houses in front of it hide it, like a beacon's.
 * A soft column that fades into the sky, a ring that spreads on the ground, and corners around a marked block.
 * Called once per frame from LevelRendererMixin; places are measured from the camera.
 */
public final class WaypointBeam {
    private WaypointBeam() {}

    private static final Identifier BEAM = Identifier.fromNamespaceAndPath("xenion-client", "textures/world/beam.png");
    private static final Identifier GROUND = Identifier.fromNamespaceAndPath("xenion-client", "textures/world/ground.png");
    private static final double GROUND_RANGE = 64;
    /** Where the column changes, in blocks above the point, and how much of its light is left there. */
    private static final float[] UP = {0, 2, 14, 45, 110, 230}, LIGHT = {1f, 0.95f, 0.8f, 0.55f, 0.24f, 0f};

    public static void submit(PoseStack pose, SubmitNodeCollector out, Vec3 cam) {
        Minecraft mc = Minecraft.getInstance();
        List<Waypoints.Point> points = Waypoints.shown(mc);
        boolean beam = Waypoints.opt("wp_beam"), ground = Waypoints.opt("wp_box");
        if (points.isEmpty() || !beam && !ground) return;
        // past this the fog would hide the light: what is farther is drawn here, smaller, so it looks the same
        double reach = Math.max(24, mc.options.getEffectiveRenderDistance() * 16 * 0.7);
        float time = (System.currentTimeMillis() % 1_000_000L) / 1000f;
        int n = points.size();
        double[] base = new double[n];
        boolean[] solid = new boolean[n];
        for (int i = 0; i < n; i++) {
            Waypoints.Point p = points.get(i);
            base[i] = p.y;
            if (cam.distanceToSqr(Waypoints.center(p)) > GROUND_RANGE * GROUND_RANGE) continue;
            BlockPos at = new BlockPos(p.x, p.y, p.z);
            VoxelShape shape = mc.level.getBlockState(at).getCollisionShape(mc.level, at);
            if (!shape.isEmpty()) { solid[i] = true; base[i] = p.y + shape.max(Direction.Axis.Y); }
        }
        if (beam) out.submitCustomGeometry(pose, RenderTypes.beaconBeam(BEAM, true), (at, v) -> {
            for (int i = 0; i < n; i++) column(at, v, points.get(i), base[i], cam, reach, time);
        });
        if (ground) {
            out.submitCustomGeometry(pose, RenderTypes.beaconBeam(GROUND, true), (at, v) -> {
                for (int i = 0; i < n; i++) ground(at, v, points.get(i), base[i], cam, time);
            });
            out.submitCustomGeometry(pose, RenderTypes.beaconBeam(BEAM, true), (at, v) -> {
                for (int i = 0; i < n; i++) if (solid[i]) corners(at, v, points.get(i), cam);
            });
        }
    }

    /** Flat to the camera but always upright: a wide glow with a thin, nearly white line in it. */
    private static void column(PoseStack.Pose at, VertexConsumer v, Waypoints.Point p, double base, Vec3 cam, double reach, float time) {
        double x = p.x + 0.5 - cam.x, z = p.z + 0.5 - cam.z, far = Math.hypot(x, z);
        if (far < 0.3) return;
        double k = Math.min(1, reach / far);
        // it steps back when you are close, so it isn't in your face
        float a = 0.12f + 0.88f * Anim.clamp((float) (far - 2) / 8f);
        float half = (float) Math.max(0.42, far * k * 0.011);
        float rx = (float) (-z / far), rz = (float) (x / far);
        float run = time * 0.22f % 1f;
        for (int layer = 0; layer < 2; layer++) {
            float w = layer == 0 ? half : half * 0.3f;
            int rgb = layer == 0 ? p.color : GlassTheme.mix(0xFF000000 | p.color, 0xFFFFFFFF, 0.62f) & 0xFFFFFF;
            float light = a * (layer == 0 ? 0.62f : 0.9f);
            for (int s = 0; s + 1 < UP.length; s++) {
                float y0 = (float) ((base + UP[s] - cam.y) * k), y1 = (float) ((base + UP[s + 1] - cam.y) * k);
                int c0 = argb(light * LIGHT[s], rgb), c1 = argb(light * LIGHT[s + 1], rgb);
                float v0 = -UP[s] / 14f + run, v1 = -UP[s + 1] / 14f + run;
                float cx = (float) (x * k), cz = (float) (z * k);
                put(at, v, cx - rx * w, y1, cz - rz * w, c1, 0, v1);
                put(at, v, cx - rx * w, y0, cz - rz * w, c0, 0, v0);
                put(at, v, cx + rx * w, y0, cz + rz * w, c0, 1, v0);
                put(at, v, cx + rx * w, y1, cz + rz * w, c1, 1, v1);
            }
        }
    }

    /** A glow on the ground and a ring that spreads from it every two seconds. */
    private static void ground(PoseStack.Pose at, VertexConsumer v, Waypoints.Point p, double base, Vec3 cam, float time) {
        double x = p.x + 0.5 - cam.x, y = base + 0.02 - cam.y, z = p.z + 0.5 - cam.z, far = Math.sqrt(x * x + y * y + z * z);
        if (far > GROUND_RANGE || y > 0) return;
        float a = Anim.clamp((float) (GROUND_RANGE - far) / 16f);
        flat(at, v, x, y, z, 1.5f, argb(a * 0.75f, p.color), 0f);
        float t = Anim.still() ? 0.35f : (time + p.id * 0.37f) % 2f / 2f;
        float e = Anim.easeOut(t);
        flat(at, v, x, y + 0.01, z, 0.45f + 1.15f * e, argb(a * (1f - t) * Anim.clamp(t * 8f), GlassTheme.mix(0xFF000000 | p.color, 0xFFFFFFFF, 0.3f) & 0xFFFFFF), 0.5f);
        flat(at, v, x, y + 0.01, z, 0.5f, argb(a * 0.95f, p.color), 0.5f);
    }

    private static void flat(PoseStack.Pose at, VertexConsumer v, double x, double y, double z, float r, int argb, float u) {
        float cx = (float) x, cy = (float) y, cz = (float) z;
        put(at, v, cx - r, cy, cz - r, argb, u, 0);
        put(at, v, cx - r, cy, cz + r, argb, u, 1);
        put(at, v, cx + r, cy, cz + r, argb, u + 0.5f, 1);
        put(at, v, cx + r, cy, cz - r, argb, u + 0.5f, 0);
    }

    /** Three short lines at each corner of the block. */
    private static void corners(PoseStack.Pose at, VertexConsumer v, Waypoints.Point p, Vec3 cam) {
        float far = (float) Math.sqrt(cam.distanceToSqr(Waypoints.center(p)));
        float a = Anim.clamp((GROUND_RANGE_F - far) / 16f);
        if (a <= 0) return;
        float e = 0.015f, lo = -0.5f - e, len = 0.3f, half = Math.max(0.045f, far * 0.0035f);
        int argb = argb(a, GlassTheme.mix(0xFF000000 | p.color, 0xFFFFFFFF, 0.25f) & 0xFFFFFF);
        Vector3f mid = new Vector3f((float) (p.x + 0.5 - cam.x), (float) (p.y + 0.5 - cam.y), (float) (p.z + 0.5 - cam.z));
        Vector3f from = new Vector3f(), to = new Vector3f(), dir = new Vector3f(), side = new Vector3f();
        for (int i = 0; i < 8; i++) {
            float sx = (i & 1) == 0 ? 1 : -1, sy = (i & 2) == 0 ? 1 : -1, sz = (i & 4) == 0 ? 1 : -1;
            for (int axis = 0; axis < 3; axis++) {
                from.set(lo * sx, lo * sy, lo * sz).add(mid);
                dir.set(axis == 0 ? sx : 0, axis == 1 ? sy : 0, axis == 2 ? sz : 0);
                to.set(dir).mul(len).add(from);
                side.set(from).add(to).cross(dir);
                if (side.lengthSquared() < 1e-9f) continue;
                side.normalize(half);
                put(at, v, to.x - side.x, to.y - side.y, to.z - side.z, argb, 0, 0.5f);
                put(at, v, from.x - side.x, from.y - side.y, from.z - side.z, argb, 0, 0.5f);
                put(at, v, from.x + side.x, from.y + side.y, from.z + side.z, argb, 1, 0.5f);
                put(at, v, to.x + side.x, to.y + side.y, to.z + side.z, argb, 1, 0.5f);
            }
        }
    }
    private static final float GROUND_RANGE_F = (float) GROUND_RANGE;

    private static int argb(float a, int rgb) { return (Math.round(Anim.clamp(a) * 255) << 24) | (rgb & 0xFFFFFF); }

    private static void put(PoseStack.Pose at, VertexConsumer v, float x, float y, float z, int argb, float u, float w) {
        v.addVertex(at, x, y, z).setColor(argb).setUv(u, w).setOverlay(OverlayTexture.NO_OVERLAY).setLight(0xF000F0).setNormal(at, 0f, 1f, 0f);
    }
}
