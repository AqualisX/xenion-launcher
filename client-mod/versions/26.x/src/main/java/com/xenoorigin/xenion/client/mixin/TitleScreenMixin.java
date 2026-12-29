package com.xenoorigin.xenion.client.mixin;

import com.llamalad7.mixinextras.sugar.Local;
import com.xenoorigin.xenion.client.TitleTheme;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.TitleScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The background's credit at the bottom of the Fenix title screen. */
@Mixin(TitleScreen.class)
public abstract class TitleScreenMixin {
    @Inject(method = "extractRenderState", at = @At("TAIL"))
    private void aqualis$credit(CallbackInfo ci, @Local(argsOnly = true) GuiGraphicsExtractor g) {
        if (TitleTheme.active()) TitleTheme.credit(g, ((TitleScreen) (Object) this).width, ((TitleScreen) (Object) this).height);
    }
}
