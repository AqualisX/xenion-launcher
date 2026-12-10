package com.xenoorigin.xenion.client.mixin;

import com.xenoorigin.xenion.client.FpsMeter;
import com.xenoorigin.xenion.client.Hud;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiGraphics;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Runs once per drawn frame while in a world. */
@Mixin(Gui.class)
public abstract class GuiMixin {
    @Inject(method = "render", at = @At("TAIL"))
    private void xenion$renderHud(GuiGraphics graphics, DeltaTracker delta, CallbackInfo ci) {
        FpsMeter.tick();
        Hud.render(graphics);
    }
}
