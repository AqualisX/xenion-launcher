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
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;

/** Draws the vampire gloves on your player's arms (and on other Aqualis players who share theirs), and their aura: the same mist, sparks and bats as on Home. */
public final class GlovesLayer extends RenderLayer<AvatarRenderState, PlayerModel> {
    private final boolean slim;
    private static final long START = System.nanoTime();

    public GlovesLayer(RenderLayerParent<AvatarRenderState, PlayerModel> parent, boolean slim) {
        super(parent);
        this.slim = slim;
    }

    private static boolean mine(AvatarRenderState s) {
        Minecraft mc = Minecraft.getInstance();
        return mc.player != null && s.id == mc.player.getId();
    }

    /** Whose gloves show: yours when they're on, and other Aqualis players' who share theirs. */
    static boolean wears(AvatarRenderState s) {
        return mine(s) ? Gloves.on() : Gloves.peer(s.id) != null;
    }

    /** Mist and bats: your own setting for you, their choice for others. */
    static boolean aura(AvatarRenderState s) {
        return mine(s) ? Gloves.aura() : "vampire".equals(Gloves.peer(s.id));
    }

    @Override
    public void submit(PoseStack pose, SubmitNodeCollector out, int light, AvatarRenderState state, float yRot, float xRot) {
        if (state.isInvisible || !wears(state)) return;
        PlayerModel model = getParentModel();
        var type = RenderTypes.entityCutoutNoCull(Gloves.TEXTURE);
        boolean aura = aura(state);
        // where the body and each arm are (camera-relative world), for the aura
        Matrix4f body = new Matrix4f(pose.last().pose()), rightArm = null, leftArm = null;
        for (boolean right : new boolean[]{true, false}) {
            pose.pushPose();
            (right ? model.rightArm : model.leftArm).translateAndRotate(pose);
            out.submitModelPart(Gloves.part(right, slim), pose, type, light, OverlayTexture.NO_OVERLAY, null);
            if (right) rightArm = new Matrix4f(pose.last().pose()); else leftArm = new Matrix4f(pose.last().pose());
            pose.popPose();
        }
        if (!aura) return;
        float t = (System.nanoTime() - START) / 1e9f;
        var cam = Minecraft.getInstance().gameRenderer.getMainCamera();
        Vector3f left = new Vector3f(cam.leftVector()), up = new Vector3f(cam.upVector()), toCam = new Vector3f(cam.forwardVector()).negate();
        List<GloveAura.Bit> bits = GloveAura.at(t, slim ? 3f : 4f);
        List<GloveAura.Bit> bats = new ArrayList<>(), mist = new ArrayList<>();
        List<Vector3f> batAt = new ArrayList<>(), mistAt = new ArrayList<>();
        for (GloveAura.Bit b : bits) {
            Vector3f c = b.arm() == 0 ? body.transformPosition(Gloves.bodyPoint(b))
                : (b.arm() == 1 ? rightArm : leftArm).transformPosition(Gloves.armPoint(b));
            if (b.kind() == GloveAura.Kind.BAT) { bats.add(b); batAt.add(c); }
            else { mist.add(b); mistAt.add(c); }
        }
        // drawn in camera-relative world space, so the quads can face the camera
        PoseStack world = new PoseStack();
        out.submitCustomGeometry(world, type, (p, v) -> { for (int i = 0; i < bats.size(); i++) Gloves.quad(p, v, bats.get(i), batAt.get(i), left, up, toCam); });
        out.submitCustomGeometry(world, RenderTypes.entityTranslucentEmissive(Gloves.TEXTURE),
            (p, v) -> { for (int i = 0; i < mist.size(); i++) Gloves.quad(p, v, mist.get(i), mistAt.get(i), left, up, toCam); });
    }
}
