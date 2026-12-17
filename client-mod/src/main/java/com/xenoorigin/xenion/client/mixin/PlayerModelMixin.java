package com.xenoorigin.xenion.client.mixin;

import com.xenoorigin.xenion.client.Emotes;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Bends the player model into an idle stand or an emote after the game has posed it (see {@link Emotes}). */
@Mixin(PlayerModel.class)
public abstract class PlayerModelMixin {
    @Inject(method = "setupAnim(Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;)V", at = @At("TAIL"))
    private void aqualis$emote(AvatarRenderState state, CallbackInfo ci) {
        com.xenoorigin.xenion.client.Stands.pose((PlayerModel) (Object) this, state.id);
        Emotes.pose((PlayerModel) (Object) this, state.id);
    }
}
