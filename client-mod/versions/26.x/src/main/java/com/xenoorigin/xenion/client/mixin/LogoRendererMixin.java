package com.xenoorigin.xenion.client.mixin;

import com.xenoorigin.xenion.client.TitleMenu;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.LogoRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The Fenix main menu has its own name on its sheet. */
@Mixin(LogoRenderer.class)
public abstract class LogoRendererMixin {
    @Inject(method = "extractRenderState(Lnet/minecraft/client/gui/GuiGraphicsExtractor;IFI)V", at = @At("HEAD"), cancellable = true)
    private void aqualis$noLogo(GuiGraphicsExtractor g, int screenW, float alpha, int top, CallbackInfo ci) {
        if (TitleMenu.active()) ci.cancel();
    }
}
