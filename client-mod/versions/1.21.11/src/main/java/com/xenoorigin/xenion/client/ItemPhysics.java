package com.xenoorigin.xenion.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.entity.state.ItemEntityRenderState;
import net.minecraft.world.phys.AABB;

/**
 * Item Physics: dropped items lie flat on the ground at a random turn instead of floating and
 * spinning; blocks sit on the ground. While falling they tumble. Only how they are drawn changes.
 */
public final class ItemPhysics {
    private ItemPhysics() {}

    public static boolean on() { return AqualisConfig.on("item_physics"); }

    /** Replaces the hover and spin (the pose is back where the game started this item). */
    public static void pose(PoseStack pose, ItemEntityRenderState state, AABB box) {
        float seed = state instanceof ItemGround g ? g.aqualis$seed() : 0f;
        boolean ground = state instanceof ItemGround g && g.aqualis$ground();
        boolean flat = box.maxZ - box.minZ < 0.2; // a flat picture item, not a block
        if (ground) {
            pose.mulPose(Axis.YP.rotationDegrees(seed));
            if (flat) {
                pose.translate(0f, (float) box.maxZ + 0.01f, 0f);
                pose.mulPose(Axis.XP.rotationDegrees(90f));
            } else {
                pose.translate(0f, (float) -box.minY, 0f);
            }
        } else {
            float spin = state.ageInTicks * 18f + seed;
            pose.translate(0f, (float) ((box.maxY - box.minY) / 2), 0f);
            pose.mulPose(Axis.YP.rotationDegrees(spin));
            pose.mulPose(Axis.XP.rotationDegrees(spin * 1.3f));
            pose.translate(0f, (float) -((box.maxY + box.minY) / 2), 0f);
        }
    }
}
