package com.xenoorigin.xenion.client;

import com.xenoorigin.xenion.shared.AuraMath;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Player;

import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Capes and auras from the Shop. Yours are the settings "shop_cape" and "shop_aura", written only by the
 * launcher when you own them; other Fenix players' come from the player list, which checked the same.
 */
public final class ShopWear {
    private ShopWear() {}

    public static final Set<String> CAPES = Set.of("ember", "night", "forest", "blossom");
    /** The aura each player on screen has, by entity id (noted while their render state is built). */
    private static final Map<Integer, String> auras = new ConcurrentHashMap<>();

    /** The parts of a "wear" value from the player list that this version can draw, or null. */
    public static String known(String wear) {
        StringBuilder b = new StringBuilder();
        for (String s : wear.split(",")) {
            String i = s.trim();
            boolean ok = Wings.ITEM.equals(i) || i.startsWith("cape_") && CAPES.contains(i.substring(5)) || i.startsWith("aura_") && AuraMath.known(i.substring(5));
            if (ok) b.append(b.isEmpty() ? "" : ",").append(i);
        }
        return b.isEmpty() ? null : b.toString();
    }

    /** What follows [prefix] in a "wear" value: "cape_" in "vampire_wings,cape_ember" gives "ember"; or null. */
    public static String value(String wear, String prefix) {
        if (wear == null) return null;
        for (String s : wear.split(",")) if (s.startsWith(prefix)) return s.substring(prefix.length());
        return null;
    }

    /** Your cape from the Shop, or null. */
    public static String cape() {
        String c = AqualisConfig.str("shop_cape", "none");
        return CAPES.contains(c) ? c : null;
    }

    /** Called while the player's render state is built. */
    public static void update(Player p, int id) {
        String a = p == Minecraft.getInstance().player ? AqualisConfig.str("shop_aura", "none") : value(Badges.wearOf(p.getGameProfile().name()), "aura_");
        if (a == null || !AuraMath.known(a) || p.isInvisible() || p.isSpectator()) { auras.remove(id); return; }
        if (auras.size() > 256) auras.clear(); // filled again as players are drawn
        auras.put(id, a);
    }

    public static String aura(int id) { return auras.get(id); }
}
