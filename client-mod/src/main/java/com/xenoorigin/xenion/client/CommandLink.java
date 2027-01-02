package com.xenoorigin.xenion.client;

import net.minecraft.client.Minecraft;

import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;

/**
 * Listens on 127.0.0.1:47654 (UDP) for the launcher's in-game menu:
 * "<token> set <key> <value>", "<token> zoom <0|1>", "<token> freelook <0|1>", "<token> edit <0|1>",
 * "<token> wp ..." (see Waypoints.command), "<token> peers name …" (other Fenix players, see Badges),
 * "<token> emote <id>" (yours) and "<token> pemote <name> <id>" (another Fenix player's, see Emotes),
 * "<token> killfx <id>" (try a kill effect), "<token> lyric <text>" / "<token> song <text>" (see Lyrics).
 * "<token> tight 1" (the phone is running out of memory, see FpsBoost).
 * Messages without the right token are ignored, so other apps on the phone can't change anything.
 * Work runs on the game thread.
 */
public final class CommandLink {
    public static final int PORT = 47654;

    private CommandLink() {}

    public static void start() {
        if (AqualisConfig.token.length() < 16) { System.out.println("[Fenix Client] no launcher token: live settings are off"); return; }
        Thread t = new Thread(CommandLink::run, "Fenix command link");
        t.setDaemon(true);
        t.start();
    }

    private static void run() {
        try (DatagramSocket s = new DatagramSocket(new InetSocketAddress(InetAddress.getByAddress(new byte[] {127, 0, 0, 1}), PORT))) {
            byte[] buf = new byte[8192];
            while (true) {
                DatagramPacket p = new DatagramPacket(buf, buf.length);
                s.receive(p);
                handle(new String(p.getData(), 0, p.getLength(), StandardCharsets.UTF_8).trim());
            }
        } catch (Exception e) {
            System.out.println("[Fenix Client] command link stopped: " + e);
        }
    }

    static void handle(String msg) {
        String[] w = msg.split(" ");
        if (w.length < 3 || !constantTimeEquals(w[0], AqualisConfig.token)) return;
        Runnable job;
        switch (w[1]) {
            case "set":
                if (w.length != 4) return;
                String key = w[2], value = w[3];
                job = () -> AqualisConfig.set(key, value);
                break;
            case "zoom": { boolean v = w[2].equals("1"); job = () -> Zoom.held = v && AqualisConfig.on("zoom"); break; }
            case "freelook": { boolean v = w[2].equals("1"); job = () -> { if (v && AqualisConfig.on("freelook")) Freelook.press(); else Freelook.letGo(); }; break; }
            case "edit": { boolean v = w[2].equals("1"); job = () -> Hud.editing = v; break; }
            case "peers": { String[] rest = java.util.Arrays.copyOfRange(w, 2, w.length); job = () -> Badges.setPeers(rest); break; }
            case "emote": { String id = w[2]; job = () -> Emotes.playMine(id); break; }
            case "pemote": { if (w.length != 4) return; String n = w[2], id = w[3]; job = () -> Emotes.playFor(n, id); break; }
            case "killfx": { String id = w[2]; job = () -> KillFx.preview(id); break; }
            case "friend": { String n = w[2]; if (!n.matches("[A-Za-z0-9_]{3,16}")) return; job = () -> FriendToast.show(n); break; }
            case "lyric": case "song": {
                // the rest of the message is the text (it has spaces)
                String text = msg.substring(w[0].length() + 1 + w[1].length() + 1);
                boolean isLine = w[1].equals("lyric");
                job = () -> { if (isLine) Lyrics.line(text); else Lyrics.song(text); };
                break;
            }
            case "beat": { String[] lv = w.clone(); job = () -> Music.levels(lv, 2); break; }
            case "tight": job = FpsBoost::phoneTight; break;
            case "wp": { String[] rest = java.util.Arrays.copyOfRange(w, 2, w.length); job = () -> Waypoints.command(rest); break; }
            default: return;
        }
        Minecraft.getInstance().execute(job);
    }

    private static boolean constantTimeEquals(String a, String b) {
        if (a.length() != b.length()) return false;
        int r = 0;
        for (int i = 0; i < a.length(); i++) r |= a.charAt(i) ^ b.charAt(i);
        return r == 0;
    }
}
