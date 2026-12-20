package com.xenoorigin.xenion.client;

import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.resources.ClientPackSource;
import net.minecraft.network.chat.Component;
import net.minecraft.server.packs.PackLocationInfo;
import net.minecraft.server.packs.PackResources;
import net.minecraft.server.packs.PackSelectionConfig;
import net.minecraft.server.packs.PathPackResources;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.repository.PackCompatibility;
import net.minecraft.server.packs.repository.PackSource;
import net.minecraft.server.packs.repository.RepositorySource;
import net.minecraft.world.flag.FeatureFlagSet;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;

/**
 * The mod's own pictures and shaders (cape, name tag mark, motion blur) as a built-in resource pack
 * that is always on. Without this, the game only finds them when Fabric API happens to be installed.
 */
public final class OwnPack {
    private static final String ID = "xenion-client";

    private OwnPack() {}

    /** True for the game's resource pack list (not a world's data packs), when nothing else loads our assets. */
    public static boolean wanted(RepositorySource[] sources) {
        if (FabricLoader.getInstance().isModLoaded("fabric-resource-loader-v0")) return false;
        for (RepositorySource s : sources) if (s instanceof ClientPackSource) return true;
        return false;
    }

    public static final RepositorySource SOURCE = add -> {
        Path root = root();
        if (root == null) return;
        PackLocationInfo info = new PackLocationInfo(ID, Component.literal("Aqualis Client"), PackSource.BUILT_IN, Optional.empty());
        Pack.ResourcesSupplier open = new Pack.ResourcesSupplier() {
            @Override public net.minecraft.server.packs.PackMetadataResources openMetadata(PackLocationInfo i) { return new PathPackResources(i, root); }
            @Override public java.util.stream.Stream<PackResources> openResources(PackLocationInfo i, Pack.Metadata m) { return java.util.stream.Stream.of(new PathPackResources(i, root)); }
        };
        Pack.Metadata meta = new Pack.Metadata(Component.literal("Pictures and shaders for Aqualis Client"), PackCompatibility.COMPATIBLE, FeatureFlagSet.of(), List.of());
        // required: always on; at the bottom, so the player's own packs can still change these pictures
        add.accept(new Pack(info, open, meta, new PackSelectionConfig(true, Pack.Position.BOTTOM, false)));
    };

    /** The folder or jar root that holds assets/xenion-client. */
    private static Path root() {
        return FabricLoader.getInstance().getModContainer(ID)
                .flatMap(c -> c.getRootPaths().stream().filter(p -> Files.isDirectory(p.resolve("assets").resolve(ID))).findFirst())
                .orElse(null);
    }
}
