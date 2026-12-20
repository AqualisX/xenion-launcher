package com.xenoorigin.xenion.client.mixin.v26;

import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.screens.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** 26.3: screens are opened through Gui.setScreen (was Minecraft.setScreen). Big GUI picks its scale first. */
@Mixin(Gui.class)
public abstract class GuiScreenMixin {
    @Inject(method = "setScreen", at = @At("HEAD"))
    private void aqualis$screen(Screen screen, CallbackInfo ci) { com.xenoorigin.xenion.client.BigGui.beforeScreen(screen); }
}
