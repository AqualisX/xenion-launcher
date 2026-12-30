package com.xenoorigin.xenion.client.mixin;

import com.llamalad7.mixinextras.sugar.Local;
import com.xenoorigin.xenion.client.TitleMenu;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.PlayerSkinWidget;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Turns the game's title screen into the Fenix main menu (see {@link TitleMenu}). */
@Mixin(TitleScreen.class)
public abstract class TitleScreenMixin extends Screen {
    @Unique private boolean aqualis$arranged;

    protected TitleScreenMixin(Component title) { super(title); }

    @Inject(method = "init", at = @At("TAIL"))
    private void aqualis$again(CallbackInfo ci) { aqualis$arranged = false; }

    /** Not in init: other mods add their buttons after it. */
    @Inject(method = "extractRenderState", at = @At("HEAD"))
    private void aqualis$arrange(CallbackInfo ci) {
        if (!TitleMenu.active()) return;
        if (!aqualis$arranged) {
            aqualis$arranged = true;
            PlayerSkinWidget you = TitleMenu.player(this);
            if (you != null) addRenderableWidget(you);
            TitleMenu.arrange(this);
        }
        TitleMenu.frame();
    }

    @Inject(method = "extractRenderState", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/screens/Screen;extractRenderState"))
    private void aqualis$sheet(CallbackInfo ci, @Local(argsOnly = true) GuiGraphicsExtractor g) {
        if (TitleMenu.active()) TitleMenu.sheet(g, width, height);
    }

    /** Its little pictures sit where the game's Realms button was. */
    @Inject(method = "realmsNotificationsEnabled", at = @At("HEAD"), cancellable = true)
    private void aqualis$noRealmsNews(CallbackInfoReturnable<Boolean> cir) {
        if (TitleMenu.active()) cir.setReturnValue(false);
    }
}
