package com.xenoorigin.xenion.client.mixin;

import com.llamalad7.mixinextras.sugar.Local;
import com.xenoorigin.xenion.client.TitleMenu;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.AbstractWidget;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The game's sliders in our glass (see {@link TitleMenu}). */
@Mixin(AbstractSliderButton.class)
public abstract class AbstractSliderButtonMixin {
    @Shadow protected double value;

    @Inject(method = "extractWidgetRenderState", at = @At("HEAD"), cancellable = true)
    private void aqualis$glass(CallbackInfo ci, @Local(argsOnly = true) GuiGraphicsExtractor g) {
        if (!TitleMenu.glass()) return;
        TitleMenu.slider(g, (AbstractWidget) (Object) this, value);
        ci.cancel();
    }
}
