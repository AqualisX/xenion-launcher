package com.xenoorigin.xenion.client.mixin;

import com.xenoorigin.xenion.client.Badges;
import com.xenoorigin.xenion.client.Capes;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.world.entity.Avatar;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Puts the Aqualis mark in front of the name tag of Aqualis players (you, and known peers), and notes their preset cape. */
@Mixin(AvatarRenderer.class)
public abstract class AvatarRendererMixin {
    @Inject(method = "extractRenderState(Lnet/minecraft/world/entity/Avatar;Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;F)V", at = @At("TAIL"))
    private void aqualis$badge(Avatar entity, AvatarRenderState state, float partialTick, CallbackInfo ci) {
        if (!(entity instanceof Player p)) return;
        boolean mine = p == Minecraft.getInstance().player;
        String name = p.getGameProfile().name();
        if (!mine) Capes.setPeerCape(state.id, Badges.capeOf(name));
        com.xenoorigin.xenion.client.Emotes.bind(p, state.id, mine);
        com.xenoorigin.xenion.client.Stands.bind(p, state.id, mine, com.xenoorigin.xenion.client.Emotes.active(state.id));
        if (state.nameTag != null && Badges.on() && (mine || Badges.isPeer(name))) state.nameTag = Badges.mark(state.nameTag);
    }
}
