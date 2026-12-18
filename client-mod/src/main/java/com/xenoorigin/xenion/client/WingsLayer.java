package com.xenoorigin.xenion.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;

/** Draws the vampire wings on your back, and on other Aqualis players who own and share theirs. */
public final class WingsLayer extends RenderLayer<AvatarRenderState, PlayerModel> {
    public WingsLayer(RenderLayerParent<AvatarRenderState, PlayerModel> parent) {
        super(parent);
    }

    @Override
    public void submit(PoseStack pose, SubmitNodeCollector out, int light, AvatarRenderState state, float yRot, float xRot) {
        if (state.isInvisible || !Wings.on(state.id)) return;
        PlayerModel model = getParentModel();
        var type = RenderTypes.entityCutoutNoCull(Wings.TEXTURE);
        float sweep = Wings.sweep(state.id);
        for (Wings.Piece p : Wings.pieces()) {
            pose.pushPose();
            model.body.translateAndRotate(pose);
            pose.translate(p.px(), p.py(), p.pz());
            pose.mulPose(Axis.YP.rotationDegrees(Wings.angle(p.right(), sweep)));
            pose.translate(-p.px(), -p.py(), -p.pz());
            out.submitModelPart(p.part(), pose, type, light, OverlayTexture.NO_OVERLAY, null);
            pose.popPose();
        }
    }
}
