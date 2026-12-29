package com.xenoorigin.xenion.client.mixin;

import com.mojang.renderpearl.api.textures.GpuTextureView;
import net.minecraft.client.renderer.texture.OverlayTexture;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.gen.Accessor;

/** The texture behind the red hurt tint (see HitColor). */
@Mixin(OverlayTexture.class)
public interface OverlayTextureAccessor {
    @Accessor("textureView")
    GpuTextureView aqualis$view();

    @Mutable
    @Accessor("textureView")
    void aqualis$setView(GpuTextureView view);
}
