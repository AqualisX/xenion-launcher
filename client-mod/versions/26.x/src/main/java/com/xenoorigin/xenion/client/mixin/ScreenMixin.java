package com.xenoorigin.xenion.client.mixin;

import com.llamalad7.mixinextras.sugar.Local;
import com.xenoorigin.xenion.client.TitleMenu;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Your island behind the main menu and every screen you open from it. */
@Mixin(Screen.class)
public abstract class ScreenMixin {
    @Shadow public int width;
    @Shadow public int height;

    @Inject(method = "extractPanorama", at = @At("HEAD"), cancellable = true)
    private void aqualis$island(CallbackInfo ci, @Local(argsOnly = true) GuiGraphicsExtractor g) {
        if (TitleMenu.scene(g, width, height)) ci.cancel();
    }
}
