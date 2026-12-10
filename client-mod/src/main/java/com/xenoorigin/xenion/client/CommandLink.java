package com.xenoorigin.xenion.client;

import net.minecraft.client.Minecraft;

import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;

/**
 * Listens on 127.0.0.1:47654 (UDP) for the launcher's in-game panel: "<token> set <key> <0|1>" or
 * "<token> zoom <0|1>". Messages without the right token are ignored, so other apps on the phone
 * can't change anything. Work runs on the game thread.
 */
public final class CommandLink {
    public static final int PORT = 47654;

    private CommandLink() {}

    public static void start() {
        if (AqualisConfig.token.length() < 16) { System.out.println("[Aqualis Client] no launcher token: live settings are off"); return; }
        Thread t = new Thread(CommandLink::run, "Aqualis command link");
        t.setDaemon(true);
        t.start();
    }

    private static void run() {
        try (DatagramSocket s = new DatagramSocket(new InetSocketAddress(InetAddress.getByAddress(new byte[] {127, 0, 0, 1}), PORT))) {
            byte[] buf = new byte[256];
            while (true) {
                DatagramPacket p = new DatagramPacket(buf, buf.length);
                s.receive(p);
                String msg = new String(p.getData(), 0, p.getLength(), StandardCharsets.US_ASCII).trim();
                handle(msg);
            }
        } catch (Exception e) {
            System.out.println("[Aqualis Client] command link stopped: " + e);
        }
    }

    static void handle(String msg) {
        String[] w = msg.split(" ");
        if (w.length < 3 || !constantTimeEquals(w[0], AqualisConfig.token)) return;
        Runnable job;
        if (w[1].equals("set") && w.length == 4) {
            String key = w[2]; boolean v = w[3].equals("1");
            job = () -> AqualisConfig.set(key, v);
        } else if (w[1].equals("zoom")) {
            boolean v = w[2].equals("1");
            job = () -> Zoom.held = v && AqualisConfig.zoom;
        } else return;
        Minecraft.getInstance().execute(job);
    }

    private static boolean constantTimeEquals(String a, String b) {
        if (a.length() != b.length()) return false;
        int r = 0;
        for (int i = 0; i < a.length(); i++) r |= a.charAt(i) ^ b.charAt(i);
        return r == 0;
    }
}
