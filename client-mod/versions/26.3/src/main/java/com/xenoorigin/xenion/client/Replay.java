package com.xenoorigin.xenion.client;

import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.network.chat.Component;

import java.io.BufferedOutputStream;
import java.io.DataOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * Fight Replay Clip: while you are fighting, keeps the last few seconds of your screen as small
 * pictures (10 a second). When you get a kill it waits a moment, writes them to
 * aqualis/replays/ in the game folder and tells the launcher, which turns them into a short
 * video in your Gallery (Movies/Aqualis) and deletes the pictures. Nothing leaves the phone.
 * Outside a fight nothing is kept, so it costs nothing while you build or explore.
 */
public final class Replay {
    private Replay() {}

    static final int FPS = 10;
    private static final int H = 180;
    private static byte[][] ring;
    private static int w, count, head;
    private static long lastGrab, saveAt;
    private static volatile boolean grabbing, writing;

    private static int seconds() {
        switch (AqualisConfig.str("replay_length", "8")) {
            case "5": return 5;
            case "12": return 12;
            default: return 8;
        }
    }

    /** Something you hit died: save once the death has played out. */
    static void kill() {
        if (AqualisConfig.on("fight_replay") && count > FPS) saveAt = System.currentTimeMillis() + 1500;
    }

    private static boolean fighting(long now) {
        return now - Combat.targetAt < 15000 || now - Combat.comboAt < 15000 || saveAt != 0;
    }

    /** Every frame. */
    public static void tick() {
        Minecraft mc = Minecraft.getInstance();
        long now = System.currentTimeMillis();
        if (!AqualisConfig.on("fight_replay") || mc.level == null || mc.player == null) { drop(); return; }
        if (saveAt != 0 && now >= saveAt) { saveAt = 0; save(mc); }
        if (!fighting(now)) { if (count > 0 && saveAt == 0) { count = 0; head = 0; } return; }
        if (grabbing || now - lastGrab < 1000 / FPS) return;
        lastGrab = now;
        var target = mc.gameRenderer.mainRenderTarget();
        int sw = target.width, sh = target.height;
        if (sw <= 0 || sh <= 0) return;
        int fw = Math.min(448, Math.round(H * (float) sw / sh / 2f) * 2);
        int cap = seconds() * FPS;
        if (ring == null || ring.length != cap || fw != w) { ring = new byte[cap][]; w = fw; count = 0; head = 0; }
        int scale = Math.max(1, sh / (H * 2)); // let the game shrink it first, then pick pixels
        grabbing = true;
        try {
            Screenshot.takeScreenshot(target, scale, img -> {
                try { keep(img); } finally { img.close(); grabbing = false; }
            });
        } catch (Throwable t) {
            grabbing = false;
        }
    }

    private static void keep(NativeImage img) {
        if (ring == null) return;
        int iw = img.getWidth(), ih = img.getHeight();
        byte[] f = ring[head];
        if (f == null || f.length != w * H * 3) f = ring[head] = new byte[w * H * 3];
        int i = 0;
        for (int y = 0; y < H; y++) {
            int sy = Math.min(ih - 1, y * ih / H);
            for (int x = 0; x < w; x++) {
                int c = img.getPixel(Math.min(iw - 1, x * iw / w), sy); // ARGB
                f[i++] = (byte) (c >> 16); f[i++] = (byte) (c >> 8); f[i++] = (byte) c;
            }
        }
        head = (head + 1) % ring.length;
        count = Math.min(ring.length, count + 1);
    }

    private static void save(Minecraft mc) {
        if (writing || ring == null || count < FPS) return;
        List<byte[]> frames = new ArrayList<>(count);
        for (int k = 0; k < count; k++) {
            byte[] f = ring[(head - count + k + ring.length) % ring.length];
            if (f != null) frames.add(Arrays.copyOf(f, f.length));
        }
        int fw = w;
        File dir = new File(mc.gameDirectory, "aqualis/replays");
        String name = "fight-" + new SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(new Date()) + ".aqr";
        writing = true;
        Thread t = new Thread(() -> {
            try {
                dir.mkdirs();
                File[] old = dir.listFiles((d, n) -> n.endsWith(".aqr"));
                if (old != null && old.length >= 5) { Arrays.sort(old); for (int k = 0; k <= old.length - 5; k++) old[k].delete(); }
                File out = new File(dir, name);
                File tmp = new File(dir, name + ".part");
                try (DataOutputStream o = new DataOutputStream(new BufferedOutputStream(new FileOutputStream(tmp), 1 << 16))) {
                    o.writeInt(0x41515231); // "AQR1"
                    o.writeInt(fw); o.writeInt(H); o.writeInt(FPS); o.writeInt(frames.size());
                    for (byte[] f : frames) o.write(f);
                }
                if (!tmp.renameTo(out)) return;
                FpsMeter.send("replay " + out.getName());
                mc.execute(() -> { if (mc.player != null) mc.gui.hud.setOverlayMessage(Component.literal("Fight clip saved • Gallery > Movies > Aqualis"), false); });
            } catch (Exception e) {
                System.out.println("[Aqualis Client] replay: " + e);
            } finally {
                writing = false;
            }
        }, "aqualis-replay");
        t.setDaemon(true);
        t.start();
    }

    private static void drop() {
        if (ring != null) { ring = null; count = 0; head = 0; saveAt = 0; }
    }
}
