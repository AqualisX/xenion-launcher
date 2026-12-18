package com.xenoorigin.xenion.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;

import java.util.Set;

/** Draws Shop items (crown, halo, wings) on you and on other Aqualis players who share theirs. */
public final class CosmeticsLayer extends RenderLayer<AvatarRenderState, PlayerModel> {
    private static final long START = System.nanoTime();

    public CosmeticsLayer(RenderLayerParent<AvatarRenderState, PlayerModel> parent) {
        super(parent);
    }

    @Override
    public void submit(PoseStack pose, SubmitNodeCollector out, int light, AvatarRenderState state, float yRot, float xRot) {
        if (state.isInvisible) return;
        Minecraft mc = Minecraft.getInstance();
        boolean mine = mc.player != null && state.id == mc.player.getId();
        Set<String> wear = mine ? Cosmetics.mine() : Cosmetics.peer(state.id);
        if (wear.isEmpty()) return;
        PlayerModel model = getParentModel();
        var type = RenderTypes.entityCutoutNoCull(Cosmetics.TEXTURE);
        float t = (System.nanoTime() - START) / 1e9f;
        for (String item : wear) {
            for (Cosmetics.Piece p : Cosmetics.of(item)) {
                pose.pushPose();
                (p.head() ? model.head : model.body).translateAndRotate(pose);
                float a = Cosmetics.angle(p.motion(), t, false);
                if (a != 0f || p.motion() == Cosmetics.Motion.SPIN) {
                    pose.translate(p.px(), p.py() + Cosmetics.bob(p.motion(), t, false), p.pz());
                    pose.mulPose(Axis.YP.rotationDegrees(a));
                    pose.translate(-p.px(), -p.py(), -p.pz());
                }
                out.submitModelPart(p.part(), pose, type, light, OverlayTexture.NO_OVERLAY, null);
                pose.popPose();
            }
        }
    }
}
