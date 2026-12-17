package com.xenoorigin.xenion.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;

/** Draws the vampire gloves on your player's arms, and their bats and mist (see {@link Gloves}). */
public final class GlovesLayer extends RenderLayer<AvatarRenderState, PlayerModel> {
    private final boolean slim;
    private static final long START = System.nanoTime();

    public GlovesLayer(RenderLayerParent<AvatarRenderState, PlayerModel> parent, boolean slim) {
        super(parent);
        this.slim = slim;
    }

    /** Whose gloves show: yours, when they're on. */
    static boolean wears(AvatarRenderState s) {
        Minecraft mc = Minecraft.getInstance();
        return mc.player != null && s.id == mc.player.getId() && Gloves.on();
    }

    @Override
    public void submit(PoseStack pose, SubmitNodeCollector out, int light, AvatarRenderState state, float yRot, float xRot) {
        if (state.isInvisible || !wears(state)) return;
        PlayerModel model = getParentModel();
        var type = RenderTypes.entityCutoutNoCull(Gloves.TEXTURE);
        boolean aura = Gloves.aura();
        for (boolean right : new boolean[]{true, false}) {
            pose.pushPose();
            (right ? model.rightArm : model.leftArm).translateAndRotate(pose);
            out.submitModelPart(Gloves.part(right, slim), pose, type, light, OverlayTexture.NO_OVERLAY, null);
            if (aura) Gloves.puff(state.id, right, pose.last().pose());
            pose.popPose();
        }
        if (aura) {
            float t = (System.nanoTime() - START) / 1e9f;
            out.submitCustomGeometry(pose, type, (p, v) -> Gloves.bats(p, v, t, light));
        }
    }
}
