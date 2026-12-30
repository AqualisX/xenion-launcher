package com.xenoorigin.xenion.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.xenoorigin.xenion.shared.AuraMath;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/** The auras from the Shop round you and other Fenix players: our own little pictures (AuraMath), never the game's particles. */
public final class AuraLayer extends RenderLayer<AvatarRenderState, PlayerModel> {
    private static final Identifier SHEET = Identifier.fromNamespaceAndPath("xenion-client", "textures/cosmetic/auras.png");
    private static final float[][] UV = new float[AuraMath.FLY + 1][];
    static { for (int i = 0; i < UV.length; i++) UV[i] = AuraMath.uv(i); }

    public AuraLayer(RenderLayerParent<AvatarRenderState, PlayerModel> parent) { super(parent); }

    @Override
    public void submit(PoseStack pose, SubmitNodeCollector out, int light, AvatarRenderState state, float yRot, float xRot) {
        String kind = state.isInvisible ? null : ShopWear.aura(state.id);
        if (kind == null) return;
        float[] bits = new float[AuraMath.MOST * AuraMath.STRIDE];
        int n = AuraMath.fill(kind, (System.nanoTime() - Wings.START) / 1e9, bits);
        if (n == 0) return;
        Matrix4f at = new Matrix4f(pose.last().pose());
        var cam = Minecraft.getInstance().gameRenderer.getMainCamera();
        Vector3f left = new Vector3f(cam.leftVector()), up = new Vector3f(cam.upVector()), toCam = new Vector3f(cam.forwardVector()).negate();
        out.submitCustomGeometry(new PoseStack(), RenderTypes.entityTranslucentEmissive(SHEET), (p, v) -> {
            Vector3f c = new Vector3f();
            for (int i = 0; i < n; i++) draw(p, v, bits, i * AuraMath.STRIDE, at, c, left, up, toCam);
        });
    }

    /** One thing, flat to the camera. Its place is in model pixels, y up from the feet; the game's model has y down from the neck, 24 above them. */
    private static void draw(PoseStack.Pose p, VertexConsumer v, float[] b, int o, Matrix4f at, Vector3f c, Vector3f left, Vector3f up, Vector3f toCam) {
        at.transformPosition(c.set(b[o + 1] / 16f, (24f - b[o + 2]) / 16f, -b[o + 3] / 16f));
        float hw = b[o + 4] / 16f, hh = b[o + 5] / 16f, co = (float) Math.cos(b[o + 6]), si = (float) Math.sin(b[o + 6]);
        float[] uv = UV[(int) b[o]];
        int col = ((int) (b[o + 10] * 255) << 24) | ((int) (b[o + 7] * 255) << 16) | ((int) (b[o + 8] * 255) << 8) | (int) (b[o + 9] * 255);
        for (int k = 0; k < 4; k++) {
            float r = k == 0 || k == 3 ? -hw : hw, u = k < 2 ? hh : -hh;   // to the right, and up, on the screen
            float l = -(r * co - u * si), w = r * si + u * co;
            v.addVertex(p, c.x + left.x * l + up.x * w, c.y + left.y * l + up.y * w, c.z + left.z * l + up.z * w)
                .setColor(col).setUv(r < 0 ? uv[0] : uv[2], u > 0 ? uv[1] : uv[3])
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(0xF000F0).setNormal(p, toCam.x, toCam.y, toCam.z);
        }
    }
}
