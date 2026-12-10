package com.xenoorigin.xenion.client;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.Identifier;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The Aqualis mark in front of a name tag. Shown for you, and for other Aqualis players the
 * launcher tells us about ("peers"), once the Aqualis player list is online.
 */
public final class Badges {
    private static final FontDescription ICONS = new FontDescription.Resource(Identifier.fromNamespaceAndPath("xenion-client", "icons"));
    /** Lower-case names of other players known to use Aqualis. */
    public static final Set<String> peers = ConcurrentHashMap.newKeySet();

    private Badges() {}

    public static boolean on() { return !"0".equals(AqualisConfig.str("badge", "1")); }

    public static boolean isPeer(String name) { return name != null && peers.contains(name.toLowerCase(java.util.Locale.ROOT)); }

    /** "<mark> Name" */
    public static Component mark(Component name) {
        MutableComponent icon = Component.literal("").withStyle(Style.EMPTY.withFont(ICONS).withColor(ChatFormatting.WHITE));
        return Component.empty().append(icon).append(Component.literal(" ")).append(name);
    }

    /** Replaces the list from the launcher: "peers name1 name2 …" (names only, at most 200). */
    public static void setPeers(String[] names) {
        peers.clear();
        for (int i = 0; i < names.length && i < 200; i++) {
            String n = names[i];
            if (n.matches("[A-Za-z0-9_]{1,16}")) peers.add(n.toLowerCase(java.util.Locale.ROOT));
        }
    }
}
