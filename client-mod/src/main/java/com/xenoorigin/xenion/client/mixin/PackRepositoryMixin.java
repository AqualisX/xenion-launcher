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
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import net.minecraft.server.packs.repository.Pack;
import java.util.Collection;
import java.util.List;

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

    /** Our menu pack sits just above the game's own pictures (see MenuPack.placeAboveVanilla). */
    @Inject(method = "rebuildSelected", at = @At("RETURN"), cancellable = true)
    private void aqualis$menuAboveVanilla(Collection<String> ids, CallbackInfoReturnable<List<Pack>> cir) {
        cir.setReturnValue(com.xenoorigin.xenion.client.MenuPack.placeAboveVanilla(cir.getReturnValue()));
    }
}
