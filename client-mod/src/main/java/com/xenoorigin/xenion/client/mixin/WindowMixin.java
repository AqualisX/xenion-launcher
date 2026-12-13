package com.xenoorigin.xenion.client.mixin;

import com.mojang.blaze3d.platform.Window;
import com.xenoorigin.xenion.client.BigGui;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Bigger GUI: lets the HUD scale go past Minecraft's limit while playing. */
@Mixin(Window.class)
public abstract class WindowMixin {
    @Inject(method = "calculateScale", at = @At("RETURN"), cancellable = true)
    private void aqualis$bigger(int guiScale, boolean unicode, CallbackInfoReturnable<Integer> cir) {
        int s = BigGui.adjust((Window) (Object) this, cir.getReturnValueI());
        if (s != cir.getReturnValueI()) cir.setReturnValue(s);
    }
}
