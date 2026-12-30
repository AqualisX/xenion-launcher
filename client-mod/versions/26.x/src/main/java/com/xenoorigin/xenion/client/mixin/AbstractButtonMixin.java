package com.xenoorigin.xenion.client.mixin;

import com.xenoorigin.xenion.client.TitleMenu;
import net.minecraft.client.gui.ActiveTextCollector;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.AbstractWidget;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** With the Fenix main menu on, the game's plain buttons are painted with our glass (see {@link TitleMenu}). */
@Mixin(AbstractButton.class)
public abstract class AbstractButtonMixin {
    @Inject(method = "extractDefaultSprite", at = @At("HEAD"), cancellable = true)
    private void aqualis$glass(GuiGraphicsExtractor g, CallbackInfo ci) {
        if (!TitleMenu.glass()) return;
        TitleMenu.button(g, (AbstractWidget) (Object) this);
        ci.cancel();
    }

    @Inject(method = "extractDefaultLabel", at = @At("HEAD"), cancellable = true)
    private void aqualis$label(ActiveTextCollector out, CallbackInfo ci) {
        if (TitleMenu.label((AbstractWidget) (Object) this)) ci.cancel();
    }
}
