package com.xenoorigin.xenion.client.mixin;

import com.xenoorigin.xenion.client.OwnPack;
import net.minecraft.server.packs.repository.PackRepository;
import net.minecraft.server.packs.repository.RepositorySource;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.LinkedHashSet;
import java.util.Set;

/** Adds the mod's own resource pack to the game's resource pack list (see {@link OwnPack}). */
@Mixin(PackRepository.class)
public abstract class PackRepositoryMixin {
    @Shadow @Final @Mutable private Set<RepositorySource> sources;

    @Inject(method = "<init>", at = @At("RETURN"))
    private void aqualis$ownPack(RepositorySource[] given, CallbackInfo ci) {
        boolean own = OwnPack.wanted(given), menu = com.xenoorigin.xenion.client.MenuPack.wanted(given);
        if (!own && !menu) return;
        Set<RepositorySource> s = new LinkedHashSet<>(sources);
        if (own) s.add(OwnPack.SOURCE);
        if (menu) s.add(com.xenoorigin.xenion.client.MenuPack.SOURCE);
        sources = Set.copyOf(s);
    }
}
