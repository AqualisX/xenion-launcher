package com.xenoorigin.xenion.client;

import com.xenoorigin.xenion.shared.CrowdPick;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Avatar;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;

/**
 * FPS Boost where many players stand together: the nearest stay whole, those further off lose their armour, items, capes and
 * names, and on "nearest" the furthest aren't drawn at all. The same for a big herd of animals. It only ever draws less. See {@link CrowdPick}.
 */
public final class Crowd {
    private static final int NEAREST = 24, ANIMALS = 32;
    private static final CrowdPick players = new CrowdPick(), animals = new CrowdPick();
    private static final Near people = new Near(), herd = new Near();

    private Crowd() {}

    /** Who is around, and how far off. */
    private static final class Near {
        int[] ids = new int[64]; double[] dist = new double[64]; int n;
        void add(Entity e, Entity me) {
            if (n == ids.length) { ids = java.util.Arrays.copyOf(ids, n * 2); dist = java.util.Arrays.copyOf(dist, n * 2); }
            ids[n] = e.getId(); dist[n++] = Math.sqrt(e.distanceToSqr(me));
        }
        void pick(CrowdPick pick, int most, String what) {
            boolean was = pick.crowd();
            pick.pick(ids, dist, n, most);
            if (pick.crowd() != was) System.out.println("[Fenix Client] FPS Boost: " + what + (was ? " over" : " of " + n));
        }
    }

    static void stop() { if (players.crowd()) players.clear(); if (animals.crowd()) animals.clear(); }

    /** Four times a second: who is near and who isn't. */
    static void look(Minecraft mc) {
        String how = AqualisConfig.str("boost_crowd", "plain");
        boolean few = AqualisConfig.str("boost_far", "calm").equals("nearest");
        Entity me = mc.getCameraEntity();
        if (mc.level == null || me == null) { stop(); return; }
        people.n = herd.n = 0;
        if (few || !how.equals("off")) for (Entity e : mc.level.entitiesForRendering()) {
            if (e == me || e == mc.player) continue;
            if (e instanceof Avatar) { if (!how.equals("off")) people.add(e, me); }
            // monsters are always drawn, and so are animals with a name
            else if (few && e instanceof Mob && !(e instanceof Enemy) && !e.hasCustomName()) herd.add(e, me);
        }
        people.pick(players, how.equals("nearest") ? NEAREST : CrowdPick.EVERYONE, "crowd");
        herd.pick(animals, ANIMALS, "herd");
    }

    /** Drawn without armour, items, cape and name. */
    public static boolean plain(int id) { return players.plain(id); }
    /** Not drawn. */
    public static boolean left(int id) { return players.left(id) || animals.left(id); }
}
