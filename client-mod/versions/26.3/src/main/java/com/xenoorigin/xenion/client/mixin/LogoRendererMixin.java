package com.xenoorigin.xenion.client.mixin;

import com.xenoorigin.xenion.client.MenuPack;
import com.xenoorigin.xenion.client.TitleTheme;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.LogoRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The Aqualis name and version under the Minecraft logo on the Aqualis title screen. */
@Mixin(LogoRenderer.class)
public abstract class LogoRendererMixin {
    @Inject(method = "extractRenderState(Lnet/minecraft/client/gui/GuiGraphicsExtractor;IFI)V", at = @At("TAIL"))
    private void aqualis$badge(GuiGraphicsExtractor g, int screenW, float alpha, int top, CallbackInfo ci) {
        if (!TitleTheme.active() || alpha < 0.5f) return;
        // where "Java Edition" was when our pack hides it; below it otherwise
        TitleTheme.badge(g, screenW, top + (MenuPack.loaded ? 38 : 52));
    }
}
