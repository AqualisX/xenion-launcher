package com.xenoorigin.xenion.client;

import com.xenoorigin.xenion.shared.CrowdPick;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Avatar;
import net.minecraft.world.entity.Entity;

/**
 * FPS Boost where many players stand together: the nearest stay whole, those further off lose their armour, items, capes and
 * names, and on "nearest" the furthest aren't drawn at all. It only ever draws less. See {@link CrowdPick}.
 */
public final class Crowd {
    private static final int NEAREST = 24;
    private static final CrowdPick pick = new CrowdPick();
    private static int[] ids = new int[64];
    private static double[] dist = new double[64];

    private Crowd() {}

    static void stop() { if (pick.crowd()) pick.clear(); }

    /** Four times a second: who is near and who isn't. */
    static void look(Minecraft mc) {
        String how = AqualisConfig.str("boost_crowd", "plain");
        if (mc.level == null || how.equals("off")) { stop(); return; }
        Entity me = mc.getCameraEntity();
        if (me == null) return;
        int n = 0;
        for (Entity e : mc.level.entitiesForRendering()) {
            if (!(e instanceof Avatar) || e == me || e == mc.player) continue;
            if (n == ids.length) { ids = java.util.Arrays.copyOf(ids, n * 2); dist = java.util.Arrays.copyOf(dist, n * 2); }
            ids[n] = e.getId(); dist[n++] = Math.sqrt(e.distanceToSqr(me));
        }
        boolean was = pick.crowd();
        pick.pick(ids, dist, n, how.equals("nearest") ? NEAREST : CrowdPick.EVERYONE);
        if (pick.crowd() != was) System.out.println("[Fenix Client] FPS Boost: " + (was ? "crowd over" : "crowd of " + n));
    }

    /** Drawn without armour, items, cape and name. */
    public static boolean plain(int id) { return pick.plain(id); }
    /** Not drawn. */
    public static boolean left(int id) { return pick.left(id); }
}
