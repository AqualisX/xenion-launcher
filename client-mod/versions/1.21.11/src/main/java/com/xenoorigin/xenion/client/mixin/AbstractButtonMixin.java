package com.xenoorigin.xenion.client.mixin;

import com.xenoorigin.xenion.client.TitleTheme;
import net.minecraft.client.gui.ActiveTextCollector;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.AbstractWidget;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** On the Aqualis title screen, buttons are drawn as white liquid glass with a clean label (see {@link TitleTheme}). */
@Mixin(AbstractButton.class)
public abstract class AbstractButtonMixin {
    @Inject(method = "renderWidget", at = @At("HEAD"))
    private void aqualis$remember(GuiGraphics g, int mx, int my, float dt, CallbackInfo ci) {
        TitleTheme.current = TitleTheme.active() ? g : null;
    }

    @Inject(method = "renderDefaultSprite", at = @At("HEAD"), cancellable = true)
    private void aqualis$glass(GuiGraphics g, CallbackInfo ci) {
        if (!TitleTheme.active()) return;
        AbstractWidget w = (AbstractWidget) (Object) this;
        TitleTheme.glass(g, w.getX(), w.getY(), w.getWidth(), w.getHeight(), w.isActive() && w.isHoveredOrFocused());
        ci.cancel();
    }

    @Inject(method = "renderDefaultLabel", at = @At("HEAD"), cancellable = true)
    private void aqualis$label(ActiveTextCollector out, CallbackInfo ci) {
        GuiGraphics g = TitleTheme.current;
        if (g == null || !TitleTheme.active()) return;
        TitleTheme.label(g, (AbstractWidget) (Object) this);
        ci.cancel();
    }
}
