package com.xenoorigin.xenion.client;

import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Player;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.Identifier;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The Fenix mark in front of a name tag. Shown for you, and for other Fenix players the
 * launcher tells us about ("peers"), once the Fenix player list is online.
 */
public final class Badges {
    private static final FontDescription ICONS = new FontDescription.Resource(Identifier.fromNamespaceAndPath("xenion-client", "icons"));
    /** Lower-case names of other players known to use Fenix, to their preset cape ("" for none). */
    public static final Map<String, String> peers = new ConcurrentHashMap<>();
    private static long lastNear;

    private Badges() {}

    public static boolean on() { return !"0".equals(AqualisConfig.str("badge", "1")); }

    /** The player opted in to the Fenix player list (Client menu > Fenix mark). */
    public static boolean shared() { return "on".equals(AqualisConfig.str("badge_share", "off")); }

    public static boolean isPeer(String name) { return name != null && peers.containsKey(name.toLowerCase(Locale.ROOT)); }

    /** A known Fenix player's cape: one from the Shop, else their preset; or null. */
    public static String capeOf(String name) {
        String shop = ShopWear.value(wearOf(name), "cape_");
        if (shop != null) return shop;
        String c = name == null ? null : peers.get(name.toLowerCase(Locale.ROOT));
        return c == null || c.isEmpty() ? null : c;
    }

    /**
     * Every 5 seconds, while opted in: tells the launcher the names of the players around you
     * and a key for the server ("near <token> <server key> name …", loopback only) so it can ask the
     * Fenix player list about them and join the server's emote channel.
     */
    public static void tick() {
        long now = System.currentTimeMillis();
        if (now - lastNear < 5000) return;
        lastNear = now;
        if (!shared() || !AqualisPause.linked()) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) return;
        List<String> names = new ArrayList<>();
        for (Player p : mc.level.players()) {
            if (p == mc.player) continue;
            String n = p.getGameProfile().name();
            if (n != null && n.matches("[A-Za-z0-9_]{1,16}")) names.add(n);
            if (names.size() >= 100) break;
        }
        String srv = serverKey(mc);
        if (!names.isEmpty() || !"-".equals(srv)) FpsMeter.send("near " + AqualisConfig.token + " " + srv + (names.isEmpty() ? "" : " " + String.join(" ", names)));
    }

    /**
     * A short key for the server you're on (first 16 hex of SHA-256 of its address), so Fenix
     * players on the same server share an emote channel without the address itself being sent.
     * "-" in single player.
     */
    static String serverKey(Minecraft mc) {
        var server = mc.getCurrentServer();
        if (server == null || mc.hasSingleplayerServer() || server.ip == null) return "-";
        try {
            byte[] h = java.security.MessageDigest.getInstance("SHA-256")
                .digest(("aqualis:" + server.ip.trim().toLowerCase(Locale.ROOT)).getBytes(java.nio.charset.StandardCharsets.UTF_8));
            StringBuilder b = new StringBuilder();
            for (int i = 0; i < 8; i++) b.append(String.format("%02x", h[i]));
            return b.toString();
        } catch (java.security.NoSuchAlgorithmException e) {
            return "-";
        }
    }

    /** "<mark> Name" */
    public static Component mark(Component name) {
        MutableComponent icon = Component.literal("").withStyle(Style.EMPTY.withFont(ICONS).withColor(ChatFormatting.WHITE));
        return Component.empty().append(icon).append(Component.literal(" ")).append(name);
    }

    /** Known Fenix players' gloves ("vampire" or "vampire_plain"), by lowercase name. */
    public static final Map<String, String> peerGloves = new ConcurrentHashMap<>();

    /** A known Fenix player's gloves, or null. */
    public static String glovesOf(String name) {
        return name == null ? null : peerGloves.get(name.toLowerCase(Locale.ROOT));
    }

    /** Known Fenix players' Shop items ("vampire_wings,cape_ember"), by lowercase name; the server checked they own them. */
    public static final Map<String, String> peerWear = new ConcurrentHashMap<>();

    public static String wearOf(String name) {
        return name == null ? null : peerWear.get(name.toLowerCase(Locale.ROOT));
    }

    /** Adds Fenix players from the launcher: "peers name[=cape[/gloves[/wear]]] …" (at most 200 kept). */
    public static void setPeers(String[] names) {
        for (int i = 0; i < names.length && i < 200; i++) {
            String[] nc = names[i].split("=", 2);
            if (!nc[0].matches("[A-Za-z0-9_]{1,16}")) continue;
            String[] cg = nc.length == 2 ? nc[1].split("/", 3) : new String[]{""};
            String cape = Capes.PRESETS.contains(cg[0]) ? cg[0] : "";
            String gloves = cg.length >= 2 && Gloves.KINDS.contains(cg[1]) ? cg[1] : null;
            String wear = cg.length == 3 ? ShopWear.known(cg[2]) : null;
            String key = nc[0].toLowerCase(Locale.ROOT);
            if (peers.size() >= 200 && !peers.containsKey(key)) { peers.clear(); peerGloves.clear(); peerWear.clear(); }
            peers.put(key, cape);
            if (gloves == null) peerGloves.remove(key); else peerGloves.put(key, gloves);
            if (wear == null) peerWear.remove(key); else peerWear.put(key, wear);
        }
    }
}
