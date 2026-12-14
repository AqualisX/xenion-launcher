package com.xenoorigin.xenion.client;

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
 * The Aqualis title screen's background (a shader panorama, CC BY 4.0) as a built-in resource pack, read
 * from the folder the launcher fills: config/aqualis/menu-pack. It also hides the "Java Edition" line,
 * where {@link TitleTheme} draws the Aqualis name. It sits just above the game's own pictures, so a
 * panorama pack the player picks still wins.
 */
public final class MenuPack {
    private static final String ID = "aqualis-menu";
    /** The pack was added this session (the "Java Edition" line is hidden). */
    public static volatile boolean loaded;

    private MenuPack() {}

    public static boolean wanted(RepositorySource[] sources) {
        for (RepositorySource s : sources) if (s instanceof ClientPackSource) return true;
        return false;
    }

    static Path root() { return AqualisConfig.dir().resolve("aqualis").resolve("menu-pack"); }

    public static final RepositorySource SOURCE = add -> {
        Path root = root();
        if (!AqualisConfig.on("title_screen") || !Files.isRegularFile(root.resolve("pack.mcmeta"))) { loaded = false; return; }
        PackLocationInfo info = new PackLocationInfo(ID, Component.literal("Aqualis menu"), PackSource.BUILT_IN, Optional.empty());
        Pack.ResourcesSupplier open = new Pack.ResourcesSupplier() {
            @Override public PackResources openPrimary(PackLocationInfo i) { return new PathPackResources(i, root); }
            @Override public PackResources openFull(PackLocationInfo i, Pack.Metadata m) { return new PathPackResources(i, root); }
        };
        Pack.Metadata meta = new Pack.Metadata(Component.literal("Background: GAMING_SHORTS(RAMA), CC BY 4.0"), PackCompatibility.COMPATIBLE, FeatureFlagSet.of(), List.of());
        add.accept(new Pack(info, open, meta, new PackSelectionConfig(true, Pack.Position.BOTTOM, false)));
        loaded = true;
    };
}
