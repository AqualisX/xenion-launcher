package com.xenoorigin.xenion.client;

import net.minecraft.client.Minecraft;

import java.io.IOException;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetAddress;
import java.nio.charset.StandardCharsets;

/**
 * Measures FPS while in a world and hands it to Xenion's status bar on the phone screen
 * (the game's own corner is covered by the touch buttons). Once a second it sends
 * "<fps> <lowest of the last 10 seconds>" to Xenion over the loopback address
 * (127.0.0.1, UDP 47653): the game and Xenion's game screen run inside the same app.
 */
public final class FpsMeter {
    public static final int PORT = 47653;
    private static final int SAMPLES = 10;
    private static final int[] history = new int[SAMPLES];
    private static int filled = 0, next = 0;
    private static long lastSampleMs = 0;
    private static boolean reported = false;
    private static DatagramSocket socket;
    private static final InetAddress LOOPBACK_V4;
    static {
        InetAddress a;
        try { a = InetAddress.getByAddress(new byte[] {127, 0, 0, 1}); } catch (IOException e) { a = InetAddress.getLoopbackAddress(); }
        LOOPBACK_V4 = a;
    }

    private FpsMeter() {}

    /** Sends one short message to the launcher (HUD editor boxes). */
    public static void send(String msg) {
        try {
            if (socket == null) socket = new DatagramSocket();
            byte[] b = msg.getBytes(StandardCharsets.US_ASCII);
            socket.send(new DatagramPacket(b, b.length, LOOPBACK_V4, PORT));
        } catch (IOException | RuntimeException ignored) { }
    }

    public static void tick() {
        long now = System.currentTimeMillis();
        if (now - lastSampleMs < 1000) return;
        lastSampleMs = now;
        int fps = Minecraft.getInstance().getFps();
        history[next] = fps;
        next = (next + 1) % SAMPLES;
        filled = Math.min(filled + 1, SAMPLES);
        int low = fps;
        for (int i = 0; i < filled; i++) low = Math.min(low, history[i]);
        try {
            if (socket == null) socket = new DatagramSocket();
            byte[] b = (fps + " " + low).getBytes(StandardCharsets.US_ASCII);
            socket.send(new DatagramPacket(b, b.length, LOOPBACK_V4, PORT));
            if (!reported) { reported = true; System.out.println("[Xenion Client] FPS readout sent to 127.0.0.1:" + PORT); }
        } catch (IOException | RuntimeException e) {
            // never disturb the game over a status readout
            if (!reported) { reported = true; System.out.println("[Xenion Client] FPS readout failed: " + e); }
        }
    }
}
