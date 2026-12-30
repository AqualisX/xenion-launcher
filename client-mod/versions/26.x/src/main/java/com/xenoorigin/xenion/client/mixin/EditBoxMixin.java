package com.xenoorigin.xenion.client.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import com.xenoorigin.xenion.client.TitleMenu;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.EditBox;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** The game's boxes to type in, with our own frame (see {@link TitleMenu}). */
@Mixin(EditBox.class)
public abstract class EditBoxMixin {
    @ModifyExpressionValue(method = "extractWidgetRenderState", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/components/EditBox;isBordered()Z", ordinal = 0))
    private boolean aqualis$glass(boolean framed, @Local(argsOnly = true) GuiGraphicsExtractor g) {
        if (!framed || !TitleMenu.glass()) return framed;
        TitleMenu.field(g, (AbstractWidget) (Object) this);
        return false;
    }
}
