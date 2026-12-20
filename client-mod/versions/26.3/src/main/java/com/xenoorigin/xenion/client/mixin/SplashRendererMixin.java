package com.xenoorigin.xenion.client.mixin;

import com.xenoorigin.xenion.client.TitleTheme;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.SplashRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** No bouncing yellow splash text on the Aqualis title screen. */
@Mixin(SplashRenderer.class)
public abstract class SplashRendererMixin {
    @Inject(method = "extractRenderState", at = @At("HEAD"), cancellable = true)
    private void aqualis$noSplash(GuiGraphicsExtractor g, int w, Font font, float alpha, CallbackInfo ci) {
        if (TitleTheme.active()) ci.cancel();
    }
}
