package com.xenoorigin.xenion.client.mixin;

import com.xenoorigin.xenion.client.Cps;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Counts attack and use clicks for the CPS readout. */
@Mixin(Minecraft.class)
public abstract class MinecraftMixin {
    @Inject(method = "startAttack", at = @At("HEAD"))
    private void aqualis$attack(CallbackInfoReturnable<Boolean> cir) { Cps.left(); com.xenoorigin.xenion.client.SwordTrail.swing(); }

    @Inject(method = "tick", at = @At("HEAD"))
    private void aqualis$demo(CallbackInfo ci) { com.xenoorigin.xenion.client.Demo.tick(); com.xenoorigin.xenion.client.Loading.tick(); com.xenoorigin.xenion.client.Arrival.tick(); }

    @Inject(method = "setScreen", at = @At("HEAD"))
    private void aqualis$screen(net.minecraft.client.gui.screens.Screen screen, CallbackInfo ci) { com.xenoorigin.xenion.client.BigGui.beforeScreen(screen); }

    @Inject(method = "startUseItem", at = @At("HEAD"))
    private void aqualis$use(CallbackInfo ci) { Cps.right(); }
}
