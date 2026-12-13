package com.xenoorigin.xenion.client.mixin;

import com.xenoorigin.xenion.client.OwnSkin;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.world.entity.player.PlayerSkin;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Your own skin (offline account) on your face in the player list. */
@Mixin(PlayerInfo.class)
public abstract class PlayerInfoMixin {
    @Inject(method = "getSkin", at = @At("RETURN"), cancellable = true)
    private void aqualis$ownSkin(CallbackInfoReturnable<PlayerSkin> cir) {
        if (OwnSkin.isYou(((PlayerInfo) (Object) this).getProfile())) cir.setReturnValue(OwnSkin.apply(cir.getReturnValue()));
    }
}
