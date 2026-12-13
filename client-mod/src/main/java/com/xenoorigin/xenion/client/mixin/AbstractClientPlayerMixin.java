package com.xenoorigin.xenion.client.mixin;

import com.xenoorigin.xenion.client.OwnSkin;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.world.entity.player.PlayerSkin;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Your own skin (offline account) on yourself in the world, your hand and the inventory. */
@Mixin(AbstractClientPlayer.class)
public abstract class AbstractClientPlayerMixin {
    @Inject(method = "getSkin", at = @At("RETURN"), cancellable = true)
    private void aqualis$ownSkin(CallbackInfoReturnable<PlayerSkin> cir) {
        if (OwnSkin.isYou(((AbstractClientPlayer) (Object) this).getGameProfile())) cir.setReturnValue(OwnSkin.apply(cir.getReturnValue()));
    }
}
