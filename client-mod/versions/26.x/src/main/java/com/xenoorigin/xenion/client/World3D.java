package com.xenoorigin.xenion.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.Optional;

/**
 * Lines drawn in the world while it is drawn (as the game's own F3 + B boxes are), so walls hide
 * them: Hitbox Display and Projectile Trajectory. Called from DebugRendererMixin every frame.
 */
public final class World3D {
    private World3D() {}

    public static void emit(double camX, double camY, double camZ, float partialTick) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null || mc.gui.hud.isHidden()) return;
        if (AqualisConfig.on("hitbox")) hitboxes(mc, partialTick);
        if (AqualisConfig.on("trajectory")) trajectory(mc, partialTick);
    }

    static int color(String key, String def) {
        switch (AqualisConfig.str(key, def)) {
            case "aqua": return 0xFF7FD4FF;
            case "green": return 0xFF4ADE80;
            case "red": return 0xFFFF5A5A;
            case "yellow": return 0xFFFACC15;
            case "pink": return 0xFFF472B6;
            case "purple": return 0xFFB57BFF;
            default: return 0xFFFFFFFF;
        }
    }

    // ------------------------------------------------------------ hitboxes

    private static void hitboxes(Minecraft mc, float pt) {
        int col = color("hitbox_color", "white");
        String who = AqualisConfig.str("hitbox_who", "living");
        boolean look = "on".equals(AqualisConfig.str("hitbox_look", "off"));
        boolean firstPerson = mc.options.getCameraType().isFirstPerson();
        LocalPlayer me = mc.player;
        AABB near = me.getBoundingBox().inflate(32);
        int target = Combat.target() == null ? -1 : Combat.target().getId();
        for (Entity e : mc.level.getEntities((Entity) null, near, x -> true)) {
            if (e == me && firstPerson) continue;
            if (e.isInvisible() || e.isSpectator()) continue;
            boolean living = e instanceof LivingEntity;
            if (who.equals("players") && !(e instanceof Player)) continue;
            if (who.equals("living") && !living) continue;
            if (!living && !(e instanceof ItemEntity) && !who.equals("all")) continue;
            Vec3 lerp = e.getPosition(pt).subtract(e.position());
            AABB box = e.getBoundingBox().move(lerp);
            int c = e.getId() == target ? 0xFFFF5A5A : col;
            Gizmos.cuboid(box, GizmoStyle.stroke(c));
            if (look && living) {
                Vec3 eye = e.getEyePosition(pt);
                Gizmos.line(eye, eye.add(e.getViewVector(pt).scale(2)), 0xFF5AA8FF);
            }
        }
    }

    // ------------------------------------------------------------ trajectory

    /** How a projectile flies: speed, gravity, air drag and an aim offset (potions are thrown upward). */
    private record Kind(double speed, double gravity, double drag, float pitchOffset, boolean gravityFirst) {}

    private static Kind kind(LocalPlayer p, ItemStack st) {
        Item it = st.getItem();
        if (it instanceof BowItem) {
            if (!p.isUsingItem() || p.getUseItem() != st) return null;
            float power = BowItem.getPowerForTime(p.getTicksUsingItem());
            if (power < 0.1f) return null;
            return new Kind(power * 3.0, 0.05, 0.99, 0f, false);
        }
        if (it instanceof CrossbowItem) return CrossbowItem.isCharged(st) ? new Kind(3.15, 0.05, 0.99, 0f, false) : null;
        if (it == Items.TRIDENT) return p.isUsingItem() && p.getUseItem() == st && p.getTicksUsingItem() >= 10 ? new Kind(2.5, 0.05, 0.99, 0f, false) : null;
        if (it == Items.SNOWBALL || it == Items.EGG || it == Items.BLUE_EGG || it == Items.BROWN_EGG || it == Items.ENDER_PEARL)
            return new Kind(1.5, 0.03, 0.99, 0f, true);
        if (it == Items.SPLASH_POTION || it == Items.LINGERING_POTION) return new Kind(0.5, 0.05, 0.99, -20f, true);
        if (it == Items.EXPERIENCE_BOTTLE) return new Kind(0.7, 0.07, 0.99, -20f, true);
        if (it == Items.WIND_CHARGE) return new Kind(1.5, 0.0, 1.0, 0f, true);
        return null;
    }

    private static void trajectory(Minecraft mc, float pt) {
        LocalPlayer p = mc.player;
        ItemStack st = p.getItemInHand(InteractionHand.MAIN_HAND);
        Kind k = kind(p, st);
        if (k == null) { st = p.getItemInHand(InteractionHand.OFF_HAND); k = kind(p, st); }
        if (k == null) return;
        int col = color("traj_color", "aqua");

        float yaw = p.getViewYRot(pt), pitch = p.getViewXRot(pt) + k.pitchOffset();
        float r = (float) Math.PI / 180f;
        double dx = -Mth.sin(yaw * r) * Mth.cos(pitch * r);
        double dy = -Mth.sin(pitch * r);
        double dz = Mth.cos(yaw * r) * Mth.cos(pitch * r);
        Vec3 v = new Vec3(dx, dy, dz).normalize().scale(k.speed());
        Vec3 move = p.getDeltaMovement();
        v = v.add(move.x, p.onGround() ? 0 : move.y, move.z);
        Vec3 pos = p.getEyePosition(pt).subtract(0, 0.1, 0);
        // drawn from your hand, easing onto the real path over the first blocks, so it doesn't sit edge-on in front of your eyes
        boolean right = (st == p.getMainHandItem()) == (p.getMainArm() == net.minecraft.world.entity.HumanoidArm.RIGHT);
        Vec3 hand = new Vec3(-Mth.cos(yaw * r) * (right ? 1 : -1), 0, -Mth.sin(yaw * r) * (right ? 1 : -1)).scale(0.32).add(0, -0.22, 0);

        double travelled = 0;
        for (int i = 0; i < 300; i++) {
            if (k.gravityFirst()) v = v.subtract(0, k.gravity(), 0);
            Vec3 next = pos.add(v);
            // what it hits on the way
            HitResult block = mc.level.clip(new ClipContext(pos, next, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
            Vec3 end = block.getType() == HitResult.Type.MISS ? next : block.getLocation();
            Entity hitEntity = null;
            double best = pos.distanceToSqr(end);
            AABB sweep = new AABB(pos, end).inflate(1.0);
            for (Entity e : mc.level.getEntities(p, sweep, x -> x.isPickable() && !x.isSpectator() && x != p)) {
                Optional<Vec3> h = e.getBoundingBox().inflate(0.3).clip(pos, end);
                if (h.isPresent() && pos.distanceToSqr(h.get()) < best) { best = pos.distanceToSqr(h.get()); hitEntity = e; end = h.get(); }
            }
            double t0 = travelled, t1 = travelled + pos.distanceTo(end);
            Vec3 a = pos.add(hand.scale(Math.max(0, 1 - t0 / 8))), b = end.add(hand.scale(Math.max(0, 1 - t1 / 8)));
            if (t1 > 0.6) Gizmos.line(a, b, col, 3f);
            if (hitEntity != null) {
                Gizmos.cuboid(hitEntity.getBoundingBox().move(hitEntity.getPosition(pt).subtract(hitEntity.position())), GizmoStyle.stroke(0xFFFF5A5A, 2.5f));
                return;
            }
            if (block.getType() == HitResult.Type.BLOCK) {
                BlockPos bp = ((BlockHitResult) block).getBlockPos();
                Gizmos.cuboid(bp, 0.002f, GizmoStyle.strokeAndFill(col, 2.5f, (col & 0xFFFFFF) | 0x30000000));
                return;
            }
            travelled += pos.distanceTo(next);
            pos = next;
            boolean water = mc.level.getFluidState(BlockPos.containing(pos)).is(FluidTags.WATER);
            v = v.scale(water ? (k.gravityFirst() ? 0.8 : 0.6) : k.drag());
            if (!k.gravityFirst()) v = v.subtract(0, k.gravity(), 0);
            if (pos.y < mc.level.getMinY() - 16) return;
        }
    }
}
