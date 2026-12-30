package com.xenoorigin.xenion.client.mixin;

import net.minecraft.client.gui.components.PlayerSkinWidget;
import net.minecraft.client.model.Model;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** The two bodies the game's own skin preview draws and how far it is tipped, so ours can breathe and stay on the ground (see TitleMenu). */
@Mixin(PlayerSkinWidget.class)
public interface PlayerSkinWidgetAccessor {
    @Accessor("wideModel") Model.Simple aqualis$wide();
    @Accessor("slimModel") Model.Simple aqualis$slim();
    @Accessor("rotationX") void aqualis$tilt(float degrees);
}
