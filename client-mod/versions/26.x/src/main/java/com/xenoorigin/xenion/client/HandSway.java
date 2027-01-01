package com.xenoorigin.xenion.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;

/**
 * Dynamic Hand Sway: your hand and held item trail a little behind when you turn and look up or
 * down, then settle, like they have weight. Only how your own first-person hand is drawn changes.
 */
public final class HandSway {
    private HandSway() {}

    private static float yaw, pitch, yawSpeed, pitchSpeed;
    private static long last;
    private static boolean started;

    public static void apply(PoseStack pose, LocalPlayer p, float partialTick) {
        if (!AqualisConfig.on("hand_sway")) { started = false; return; }
        float y = p.getViewYRot(partialTick), x = p.getViewXRot(partialTick);
        long now = System.nanoTime();
        float dt = !started ? 0f : Math.min(0.1f, (now - last) / 1e9f);
        last = now;
        if (!started) { yaw = y; pitch = x; yawSpeed = pitchSpeed = 0; started = true; }
        // a light spring: the hand lags, catches up and settles, in small steps so slow phones move the same
        float fx = Mth.wrapDegrees(y - yaw), fp = x - pitch;
        if (Math.abs(fx) > 90f) { yaw = y; fx = 0; yawSpeed = 0; } // teleported or respawned
        for (float left = dt; left > 0f; left -= 0.008f) {
            float h = Math.min(0.008f, left);
            yawSpeed += (fx * 150f - yawSpeed * 19f) * h; fx -= yawSpeed * h;
            pitchSpeed += (fp * 150f - pitchSpeed * 19f) * h; fp -= pitchSpeed * h;
        }
        yaw = y - fx;
        pitch = x - fp;
        float dy = Math.clamp(Mth.wrapDegrees(y - yaw), -40f, 40f);
        float dp = Math.clamp(x - pitch, -40f, 40f);
        float s;
        switch (AqualisConfig.str("sway_amount", "normal")) {
            case "subtle": s = 0.18f; break;
            case "strong": s = 0.55f; break;
            default: s = 0.32f; break;
        }
        pose.translate(-dy * 0.0035f * s * 3f, dp * 0.0035f * s * 3f, 0f);
        Compat.rotate(pose, Axis.YP.rotationDegrees(dy * s));
        Compat.rotate(pose, Axis.XP.rotationDegrees(dp * s));
        Compat.rotate(pose, Axis.ZP.rotationDegrees(-dy * s * 0.5f));
    }
}
