package com.xenoorigin.xenion.client.mixin;

import com.xenoorigin.xenion.client.Compat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.xenoorigin.xenion.client.Capes;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.layers.CapeLayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Draws Fenix capes as a bending strip (see {@link Capes}) in place of the game's stiff cape:
 * yours, and the Fenix and Shop capes of other Fenix players. Everyone else's capes stay as the game draws them.
 */
@Mixin(CapeLayer.class)
public abstract class CapeLayerMixin {
    @Inject(method = "submit(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;ILnet/minecraft/client/renderer/entity/state/AvatarRenderState;FF)V",
        at = @At("HEAD"), cancellable = true)
    private void aqualis$cape(PoseStack pose, SubmitNodeCollector out, int light, AvatarRenderState state, float yRot, float xRot, CallbackInfo ci) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;
        boolean mine = state.id == mc.player.getId();
        if (mine && !Capes.on()) return;
        if (state.isInvisible || !state.showCape) return;
        if (state.chestEquipment.has(DataComponents.GLIDER)) return; // the elytra takes the back
        Identifier tex = mine ? Capes.texture() : Capes.peerTexture(state.id);
        if (tex == null) return;
        ci.cancel();

        Capes.Sim sim = Capes.step(state.id, state.x, state.y, state.z, state.bodyRot, state.capeLean, state.capeFlap);
        float[] a = sim.angle.clone();

        pose.pushPose();
        if (!state.chestEquipment.isEmpty()) pose.translate(0f, -0.053125f, 0.06875f);
        if (state.isCrouching) Compat.rotate(pose, Axis.XP.rotation(0.5f));
        Compat.rotate(pose, Axis.ZP.rotationDegrees(-state.capeLean2 / 2f));
        pose.scale(1f / 16f, 1f / 16f, 1f / 16f);
        out.submitCustomGeometry(pose, RenderTypes.entityCutout(tex), (p, v) -> aqualis$strip(p, v, a, light));
        pose.popPose();
    }

    /**
     * The strip in model pixels: y points down, +z is behind you. Pieces hang from the top of your
     * back (z = 2); the inside follows the chain, the outside is 1 px further out.
     */
    private static void aqualis$strip(PoseStack.Pose p, VertexConsumer v, float[] angle, int light) {
        int n = angle.length;
        float len = 16f / n;
        float[] y = new float[n + 1], z = new float[n + 1], ny = new float[n + 1], nz = new float[n + 1];
        y[0] = 0f; z[0] = 2f;
        for (int i = 0; i < n; i++) {
            double r = Math.toRadians(angle[i]);
            y[i + 1] = y[i] + (float) (Math.cos(r) * len);
            z[i + 1] = z[i] + (float) (Math.sin(r) * len);
        }
        // outward normal at each joint: the average of the pieces on either side
        for (int j = 0; j <= n; j++) {
            double r0 = Math.toRadians(angle[Math.max(0, j - 1)]), r1 = Math.toRadians(angle[Math.min(n - 1, j)]);
            float sy = (float) (-Math.sin(r0) - Math.sin(r1)), sz = (float) (Math.cos(r0) + Math.cos(r1));
            float l = (float) Math.sqrt(sy * sy + sz * sz);
            ny[j] = sy / l; nz[j] = sz / l;
        }
        for (int i = 0; i < n; i++) {
            float v0 = (1f + 16f * i / n) / 32f, v1 = (1f + 16f * (i + 1) / n) / 32f;
            float oy0 = y[i] + ny[i], oz0 = z[i] + nz[i], oy1 = y[i + 1] + ny[i + 1], oz1 = z[i + 1] + nz[i + 1];
            // outside (seen from behind you)
            aqualis$quad(p, v, light, ny[i], nz[i],
                5f, oy0, oz0, 1f / 64f, v0,  -5f, oy0, oz0, 11f / 64f, v0,
                -5f, oy1, oz1, 11f / 64f, v1,  5f, oy1, oz1, 1f / 64f, v1);
            // inside (against your back)
            aqualis$quad(p, v, light, -ny[i], -nz[i],
                -5f, y[i], z[i], 12f / 64f, v0,  5f, y[i], z[i], 22f / 64f, v0,
                5f, y[i + 1], z[i + 1], 22f / 64f, v1,  -5f, y[i + 1], z[i + 1], 12f / 64f, v1);
            // the two thin sides
            aqualis$quad(p, v, light, 0f, 0f,
                5f, y[i], z[i], 0f, v0,  5f, oy0, oz0, 1f / 64f, v0,
                5f, oy1, oz1, 1f / 64f, v1,  5f, y[i + 1], z[i + 1], 0f, v1);
            aqualis$quad(p, v, light, 0f, 0f,
                -5f, oy0, oz0, 11f / 64f, v0,  -5f, y[i], z[i], 12f / 64f, v0,
                -5f, y[i + 1], z[i + 1], 12f / 64f, v1,  -5f, oy1, oz1, 11f / 64f, v1);
        }
        // the bottom edge
        aqualis$quad(p, v, light, 0f, 1f,
            5f, y[n], z[n], 11f / 64f, 0f,  -5f, y[n], z[n], 21f / 64f, 0f,
            -5f, y[n] + ny[n], z[n] + nz[n], 21f / 64f, 1f / 32f,  5f, y[n] + ny[n], z[n] + nz[n], 11f / 64f, 1f / 32f);
    }

    private static void aqualis$quad(PoseStack.Pose p, VertexConsumer v, int light, float ny, float nz,
                                     float x0, float y0, float z0, float u0, float w0,
                                     float x1, float y1, float z1, float u1, float w1,
                                     float x2, float y2, float z2, float u2, float w2,
                                     float x3, float y3, float z3, float u3, float w3) {
        float nx = (ny == 0f && nz == 0f) ? (x0 > 0 ? 1f : -1f) : 0f;
        aqualis$vertex(p, v, light, x0, y0, z0, u0, w0, nx, ny, nz);
        aqualis$vertex(p, v, light, x1, y1, z1, u1, w1, nx, ny, nz);
        aqualis$vertex(p, v, light, x2, y2, z2, u2, w2, nx, ny, nz);
        aqualis$vertex(p, v, light, x3, y3, z3, u3, w3, nx, ny, nz);
    }

    private static void aqualis$vertex(PoseStack.Pose p, VertexConsumer v, int light, float x, float y, float z, float u, float w, float nx, float ny, float nz) {
        v.addVertex(p, x, y, z).setColor(0xFFFFFFFF).setUv(u, w).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(p, nx, ny, nz);
    }
}
