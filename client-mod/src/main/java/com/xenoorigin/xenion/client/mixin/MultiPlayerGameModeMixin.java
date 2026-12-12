package com.xenoorigin.xenion.client.mixin;

import com.xenoorigin.xenion.client.KillFx;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Remembers what you hit, for kill effects and the PvP tools (see {@link KillFx} and Combat). */
@Mixin(MultiPlayerGameMode.class)
public abstract class MultiPlayerGameModeMixin {
    @Inject(method = "attack", at = @At("HEAD"))
    private void aqualis$hit(Player player, Entity target, CallbackInfo ci) { KillFx.hit(target); com.xenoorigin.xenion.client.Combat.attack(target); }
}
