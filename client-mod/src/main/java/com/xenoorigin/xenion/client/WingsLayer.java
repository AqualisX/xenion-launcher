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
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;

/** Draws the vampire wings on your back (and on other Aqualis players who own theirs), their glowing rim and their aura. */
public final class WingsLayer extends RenderLayer<AvatarRenderState, PlayerModel> {
    public WingsLayer(RenderLayerParent<AvatarRenderState, PlayerModel> parent) {
        super(parent);
    }

    @Override
    public void submit(PoseStack pose, SubmitNodeCollector out, int light, AvatarRenderState state, float yRot, float xRot) {
        if (state.isInvisible || !Wings.on(state.id)) return;
        PlayerModel model = getParentModel();
        var solid = RenderTypes.entityCutoutNoCull(Wings.TEXTURE);
        var glowType = RenderTypes.entityTranslucentEmissive(Wings.TEXTURE);
        float t = (System.nanoTime() - Wings.START) / 1e9f;
        WingMotion.State motion = Wings.motion(state.id);
        if (motion == null) return;
        float glow = 0.55f + 0.25f * (float) Math.sin(t * Wings.BEAT * 2);
        List<Wings.Piece> pieces = Wings.pieces();
        List<Matrix4f> wingAt = new ArrayList<>();
        pose.pushPose();
        model.body.translateAndRotate(pose);
        Matrix4f body = new Matrix4f(pose.last().pose());
        for (Wings.Piece p : pieces) {
            pose.pushPose();
            pose.translate(p.px(), p.py(), p.pz());
            // the launcher's angles with the game's y and z pointing the other way: both turns flip sign
            boolean left = !p.right();
            float sweep = WingMotion.sweep(motion, left), lift = WingMotion.lift(motion, left);
            pose.mulPose(Axis.YP.rotationDegrees(left ? -sweep : sweep));
            pose.mulPose(Axis.ZP.rotationDegrees(left ? -lift : lift));
            pose.translate(-p.px(), -p.py(), -p.pz());
            wingAt.add(new Matrix4f(pose.last().pose()));
            out.submitCustomGeometry(pose, solid, (pp, v) -> Wings.drawQuads(pp, v, p.quads(), light));
            out.submitCustomGeometry(pose, glowType, (pp, v) -> Wings.drawGlow(pp, v, p.glow(), glow));
            pose.popPose();
        }
        pose.popPose();
        if (!Wings.mist()) return;
        // the aura: worked out in the wing's or body's space, drawn in camera-relative world space facing the camera
        List<float[]> edges = new ArrayList<>();
        for (Wings.Piece p : pieces) edges.add(p.edge());
        var cam = Minecraft.getInstance().gameRenderer.getMainCamera();
        Vector3f left = new Vector3f(cam.leftVector()), up = new Vector3f(cam.upVector()), toCam = new Vector3f(cam.forwardVector()).negate();
        List<GloveAura.Bit> bats = new ArrayList<>(), mist = new ArrayList<>();
        List<Vector3f> batAt = new ArrayList<>(), mistAt = new ArrayList<>();
        for (WingAura.Spot s : WingAura.at(t, edges)) {
            Matrix4f m = s.wing() < 0 ? body : wingAt.get(s.wing());
            Vector3f c = m.transformPosition(new Vector3f(s.x(), s.y(), s.z()));
            if (s.bit().kind() == GloveAura.Kind.BAT) { bats.add(s.bit()); batAt.add(c); }
            else { mist.add(s.bit()); mistAt.add(c); }
        }
        PoseStack world = new PoseStack();
        out.submitCustomGeometry(world, RenderTypes.entityCutoutNoCull(Gloves.TEXTURE),
            (p, v) -> { for (int i = 0; i < bats.size(); i++) Gloves.quad(p, v, bats.get(i), batAt.get(i), left, up, toCam); });
        out.submitCustomGeometry(world, RenderTypes.entityTranslucentEmissive(Gloves.TEXTURE),
            (p, v) -> { for (int i = 0; i < mist.size(); i++) Gloves.quad(p, v, mist.get(i), mistAt.get(i), left, up, toCam); });
    }
}
