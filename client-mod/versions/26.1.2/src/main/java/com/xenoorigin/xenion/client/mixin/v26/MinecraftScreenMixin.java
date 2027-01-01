package com.xenoorigin.xenion.client.mixin.v26;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** 26.1: screens are still opened through Minecraft.setScreen (Gui.setScreen since 26.2). Big GUI picks its scale first. */
@Mixin(Minecraft.class)
public abstract class MinecraftScreenMixin {
    @Inject(method = "setScreen", at = @At("HEAD"))
    private void aqualis$screen(Screen screen, CallbackInfo ci) { com.xenoorigin.xenion.client.BigGui.beforeScreen(screen); }
}
