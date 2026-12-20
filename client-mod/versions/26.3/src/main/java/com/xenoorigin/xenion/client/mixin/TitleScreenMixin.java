package com.xenoorigin.xenion.client.mixin;

import com.xenoorigin.xenion.client.TitleTheme;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.TitleScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The background's credit at the bottom of the Aqualis title screen. */
@Mixin(TitleScreen.class)
public abstract class TitleScreenMixin {
    @Inject(method = "extractRenderState", at = @At("TAIL"))
    private void aqualis$credit(GuiGraphicsExtractor g, int mx, int my, float dt, CallbackInfo ci) {
        if (TitleTheme.active()) TitleTheme.credit(g, ((TitleScreen) (Object) this).width, ((TitleScreen) (Object) this).height);
    }
}
