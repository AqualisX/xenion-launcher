package com.xenoorigin.xenion.client.mixin;

import com.xenoorigin.xenion.client.AqualisConfig;
import com.xenoorigin.xenion.client.Visuals;
import com.xenoorigin.xenion.client.WaypointBeam;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.state.level.LevelRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The waypoints' light, and the block outline: colour and thickness of the box around the block you look at. (26.1 calls it renderHitOutline.) */
@Mixin(LevelRenderer.class)
public abstract class LevelRendererMixin {
    @ModifyVariable(method = {"submitHitOutline", "renderHitOutline"}, at = @At("HEAD"), argsOnly = true, ordinal = 0)
    private int aqualis$outlineColor(int color) {
        return AqualisConfig.on("outline") ? Visuals.outlineColor() : color;
    }

    @ModifyVariable(method = {"submitHitOutline", "renderHitOutline"}, at = @At("HEAD"), argsOnly = true, ordinal = 0)
    private float aqualis$outlineWidth(float width) {
        return AqualisConfig.on("outline") ? Visuals.outlineWidth(width) : width;
    }

    /** With the players and animals: what is in front hides it, and it is measured from the camera too. */
    @Inject(method = "submitEntities", at = @At("TAIL"))
    private void aqualis$waypoints(PoseStack pose, LevelRenderState state, SubmitNodeCollector out, CallbackInfo ci) {
        WaypointBeam.submit(pose, out, state.cameraRenderState.pos);
    }
}
