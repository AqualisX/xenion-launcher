package com.xenoorigin.xenion.client.mixin;

import com.xenoorigin.xenion.client.AqualisConfig;
import com.xenoorigin.xenion.client.Visuals;
import net.minecraft.client.renderer.LevelRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** Block outline: colour and thickness of the box around the block you look at. (26.1 calls it renderHitOutline.) */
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
}
