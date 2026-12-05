package com.xenoorigin.xenion.client;

import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

/**
 * Measures FPS while in a world and hands it to Xenion's status bar on the phone screen
 * (the game's own corner is covered by the touch buttons). Once a second it writes
 * "<fps> <lowest of the last 10 seconds> <time in ms>" to .minecraft/xenion/fps.txt.
 */
public final class FpsMeter {
    private static final int SAMPLES = 10;
    private static final int[] history = new int[SAMPLES];
    private static int filled = 0, next = 0;
    private static long lastSampleMs = 0;
    private static long retryAfterMs = 0;
    private static boolean reported = false;

    private FpsMeter() {}

    public static void tick() {
        long now = System.currentTimeMillis();
        if (now < retryAfterMs || now - lastSampleMs < 1000) return;
        lastSampleMs = now;
        int fps = Minecraft.getInstance().getFps();
        history[next] = fps;
        next = (next + 1) % SAMPLES;
        filled = Math.min(filled + 1, SAMPLES);
        int low = fps;
        for (int i = 0; i < filled; i++) low = Math.min(low, history[i]);
        try {
            Path dir = FabricLoader.getInstance().getGameDir().resolve("xenion");
            Files.createDirectories(dir);
            Path tmp = dir.resolve("fps.txt.part");
            Path out = dir.resolve("fps.txt");
            Files.writeString(tmp, fps + " " + low + " " + now, StandardCharsets.UTF_8);
            try {
                Files.move(tmp, out, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } catch (IOException notAtomic) {
                // phone storage may refuse an atomic replace: fall back to a plain one
                Files.move(tmp, out, StandardCopyOption.REPLACE_EXISTING);
            }
            if (!reported) { reported = true; System.out.println("[Xenion Client] FPS readout -> " + out); }
        } catch (IOException | RuntimeException e) {
            // never disturb the game over a status readout; say why once and try again later
            System.out.println("[Xenion Client] FPS readout failed: " + e);
            retryAfterMs = now + 10_000;
        }
    }
}
