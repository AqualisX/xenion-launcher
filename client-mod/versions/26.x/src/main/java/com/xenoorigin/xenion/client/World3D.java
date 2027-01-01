package com.xenoorigin.xenion.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;


/**
 * Lines drawn in the world while it is drawn (as the game's own F3 + B boxes are), so walls hide
 * them: Hitbox Display. Called from DebugRendererMixin every frame.
 */
public final class World3D {
    private World3D() {}

    public static void emit(double camX, double camY, double camZ, float partialTick) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null || mc.gui.hud.isHidden()) return;
        if (AqualisConfig.on("hitbox")) hitboxes(mc, partialTick);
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
            // boxes far away fade out instead of popping in and out at the edge
            float near01 = Anim.clamp((34f - me.distanceTo(e)) / 12f);
            if (near01 <= 0.02f) continue;
            int c = Anim.color(near01, e.getId() == target ? 0xFFFF5A5A : col);
            Gizmos.cuboid(box, GizmoStyle.stroke(c));
            if (look && living) {
                Vec3 eye = e.getEyePosition(pt);
                Gizmos.line(eye, eye.add(e.getViewVector(pt).scale(2)), 0xFF5AA8FF);
            }
        }
    }
}
