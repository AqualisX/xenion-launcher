package com.xenoorigin.xenion.client.mixin;

import com.xenoorigin.xenion.client.FpsHud;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiGraphics;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Draws Xenion's HUD after the game's own HUD. */
@Mixin(Gui.class)
public abstract class GuiMixin {
    @Inject(method = "render", at = @At("TAIL"))
    private void xenion$renderHud(GuiGraphics graphics, DeltaTracker delta, CallbackInfo ci) {
        FpsHud.render(graphics);
    }
}
