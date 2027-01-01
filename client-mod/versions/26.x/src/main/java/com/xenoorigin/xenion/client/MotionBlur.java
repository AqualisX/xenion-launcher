package com.xenoorigin.xenion.client;

import com.mojang.blaze3d.pipeline.RenderTarget;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;

/**
 * Motion blur when you turn the camera: the picture is smeared along the way it moves, like a camera's shutter
 * (see {@link Smear}). Standing still or moving without turning draws nothing extra.
 * Drawn after the world and before your hand, so the hand stays sharp.
 */
public final class MotionBlur {
    private MotionBlur() {}

    private static boolean broken, warm;
    /** Drawn once without being seen, so the first turn doesn't wait for the shaders to be made. */
    private static final float[] UNSEEN = { 0.001f, 0f, 0f };

    /** Called each frame just before the hand is drawn. Render thread. */
    public static void apply(Camera camera) {
        if (broken || !AqualisConfig.on("motion_blur")) return;
        Minecraft mc = Minecraft.getInstance();
        RenderTarget target = mc.gameRenderer.mainRenderTarget();
        float fovY = Waypoints.lastFov > 1f ? Waypoints.lastFov : mc.options.fov().get(); // includes zoom
        float[] d = Smear.next(camera.yRot(), camera.xRot(), fovY, target.width / (float) Math.max(1, target.height), Smear.shutter());
        if (!warm) { warm = true; d = UNSEEN; }
        else if (d == null || mc.gui.screen() != null && mc.isPaused() || Smear.tooSlow(mc.getFps())) return;
        try {
            MotionBlurPass.draw(target, d);
        } catch (Throwable t) {
            broken = true; // never take the game down for a visual effect
            System.out.println("[Fenix] motion blur is off: " + t);
        }
    }
}
