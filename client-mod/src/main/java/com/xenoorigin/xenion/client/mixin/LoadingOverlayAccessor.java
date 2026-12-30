package com.xenoorigin.xenion.client.mixin;

import net.minecraft.client.gui.screens.LoadingOverlay;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** How far the game's own loading bar is. */
@Mixin(LoadingOverlay.class)
public interface LoadingOverlayAccessor {
    @Accessor("currentProgress") float aqualis$progress();
}
