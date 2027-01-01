package com.xenoorigin.xenion.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;

/**
 * What happens in a fight, for the PvP tools: your combo, the reach of your last hit, whether you
 * reset your sprint between hits (W-tap), who you are fighting and when something you hit dies.
 * A hit counts once the game shows the target taking damage, so clicks during its hurt time
 * (which do nothing) don't add to the combo. Everything here only reads what your game already
 * knows; nothing extra is sent to the server (Auto GG sends a normal chat message).
 */
public final class Combat {
    private Combat() {}

    // a click on an entity, waiting for the game to show the damage
    private static int pendingId = -1;
    private static long pendingAt;
    private static double pendingReach;
    private static boolean pendingSprint;

    // shown by the HUD
    static int combo, bestCombo;
    static long comboAt;
    static double reach = -1;
    static long reachAt;
    static int targetId = -1;
    static long targetAt;
    static int wtapGood, wtapAll;
    static long wtapAt;
    static boolean wtapOk;
    static int kills;
    static long killAt;

    private static boolean sprintGap;
    private static int lastHurtTime;
    private static long lastGg;
    /** Recent targets: entity id to when you last hit it, to notice a kill. */
    private static final Map<Integer, Long> hit = new HashMap<>();

    /** You attacked this entity (see MultiPlayerGameModeMixin). */
    public static void attack(Entity e) {
        Minecraft mc = Minecraft.getInstance();
        if (!(e instanceof LivingEntity le) || le.isDeadOrDying() || mc.player == null) return;
        long now = System.currentTimeMillis();
        hit.put(e.getId(), now);
        targetId = e.getId();
        targetAt = now;
        if (le.hurtTime > 0) return; // still in its hurt time: this click does nothing
        pendingId = e.getId();
        pendingAt = now;
        pendingReach = reachTo(mc.player, e);
        pendingSprint = mc.player.isSprinting();
    }

    /** Distance from your eyes to the nearest point of its hitbox, like the server measures it. */
    static double reachTo(LocalPlayer p, Entity e) {
        Vec3 eye = p.getEyePosition();
        AABB b = e.getBoundingBox();
        double x = Math.max(b.minX, Math.min(b.maxX, eye.x));
        double y = Math.max(b.minY, Math.min(b.maxY, eye.y));
        double z = Math.max(b.minZ, Math.min(b.maxZ, eye.z));
        return eye.distanceTo(new Vec3(x, y, z));
    }

    /** Every frame. */
    public static void tick() {
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        LocalPlayer me = mc.player;
        if (level == null || me == null) { reset(); return; }
        long now = System.currentTimeMillis();

        // the hit landed: the target shows damage
        if (pendingId >= 0) {
            Entity e = level.getEntity(pendingId);
            // looked at before giving up on it, so a slow frame doesn't lose the hit
            if (e instanceof LivingEntity le && le.hurtTime > 0) {
                landed(now);
                pendingId = -1;
            } else if (now - pendingAt > 600 || e == null) pendingId = -1;
        }

        // you got hit: the combo ends
        if (me.hurtTime > lastHurtTime && me.hurtTime > 0) combo = 0;
        lastHurtTime = me.hurtTime;
        if (combo > 0 && now - comboAt > 3000) combo = 0;
        if (!me.isSprinting()) sprintGap = true;
        if (now - wtapAt > 8000 && wtapAll > 0 && combo == 0) { wtapAll = 0; wtapGood = 0; }

        // something you hit died
        for (Iterator<Map.Entry<Integer, Long>> it = hit.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<Integer, Long> en = it.next();
            if (now - en.getValue() > 3000) { it.remove(); continue; }
            Entity e = level.getEntity(en.getKey());
            if (e == null) { it.remove(); continue; }
            if (e instanceof LivingEntity le && le.isDeadOrDying()) { it.remove(); killed(le, now); }
        }
        if (me.isDeadOrDying()) { combo = 0; hit.clear(); }
    }

    private static void landed(long now) {
        combo = now - comboAt > 3000 ? 1 : combo + 1;
        bestCombo = Math.max(bestCombo, combo);
        comboAt = now;
        reach = pendingReach;
        reachAt = now;
        if (pendingSprint) {
            wtapAll++;
            wtapOk = sprintGap;
            if (sprintGap) wtapGood++;
            wtapAt = now;
        }
        sprintGap = false;
        Aura.hit();
    }

    private static void killed(LivingEntity e, long now) {
        kills++;
        killAt = now;
        Aura.kill();
        Replay.kill();
        autoGg(e, now);
    }

    /** Auto GG: a chat message when you get a kill. */
    private static void autoGg(LivingEntity e, long now) {
        if (!AqualisConfig.on("auto_gg")) return;
        if (!"all".equals(AqualisConfig.str("gg_who", "players")) && !(e instanceof Player)) return;
        if (now - lastGg < 2000) return; // two kills at once: one message
        lastGg = now;
        String text;
        switch (AqualisConfig.str("gg_text", "gg")) {
            case "GG": text = "GG"; break;
            case "gg_wp": text = "gg wp"; break;
            case "good_game": text = "good game"; break;
            case "ez": text = "gg ez"; break;
            default: text = "gg"; break;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.getConnection() != null) mc.getConnection().sendChat(text);
    }

    /** The living thing you are fighting, or null when you haven't hit anything for a while. */
    static LivingEntity target() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || targetId < 0 || System.currentTimeMillis() - targetAt > 8000) return null;
        Entity e = mc.level.getEntity(targetId);
        if (!(e instanceof LivingEntity le) || le.isRemoved()) return null;
        if (mc.player != null && mc.player.distanceTo(le) > 48) return null;
        return le;
    }

    /** For the launcher's preview clips: a fake fight. */
    static void demo(int hits) {
        long now = System.currentTimeMillis();
        combo = hits; comboAt = now; reach = 2.87; reachAt = now;
        wtapAll = hits; wtapGood = Math.max(0, hits - 1); wtapOk = true; wtapAt = now;
    }

    private static void reset() {
        pendingId = -1; combo = 0; reach = -1; targetId = -1; hit.clear(); wtapAll = 0; wtapGood = 0; lastHurtTime = 0;
    }
}
