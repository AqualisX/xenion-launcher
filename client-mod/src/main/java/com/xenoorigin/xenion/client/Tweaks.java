package com.xenoorigin.xenion.client;

import net.minecraft.client.CloudStatus;
import net.minecraft.client.GraphicsPreset;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.minecraft.server.level.ParticleStatus;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

/**
 * Changes to the game's own options: Toggle Sprint (the vanilla option) and FPS boost.
 * FPS boost saves the player's settings first and puts them back when it is turned off.
 * Runs on the game thread only.
 */
public final class Tweaks {
    private static boolean applied = false;

    private Tweaks() {}

    private static Path backupFile() { return AqualisConfig.dir().resolve("aqualis-boost-backup.properties"); }

    /** First frame in the game: apply what the launcher asked for. */
    public static void ensureApplied() {
        if (applied || Minecraft.getInstance().options == null) return;
        applied = true;
        applySprint();
        applyBoost();
    }

    public static void applySprint() {
        Options o = Minecraft.getInstance().options;
        if (o == null) return;
        if (o.toggleSprint().get() != AqualisConfig.toggleSprint) {
            o.toggleSprint().set(AqualisConfig.toggleSprint);
            o.save();
        }
    }

    public static void applyBoost() {
        Options o = Minecraft.getInstance().options;
        if (o == null) return;
        Path f = backupFile();
        boolean saved = Files.isRegularFile(f);
        if (AqualisConfig.boost && !saved) {
            Properties p = new Properties();
            p.setProperty("graphics", o.graphicsPreset().get().name());
            p.setProperty("clouds", o.cloudStatus().get().name());
            p.setProperty("particles", o.particles().get().name());
            p.setProperty("shadows", String.valueOf(o.entityShadows().get()));
            p.setProperty("blend", String.valueOf(o.biomeBlendRadius().get()));
            p.setProperty("render", String.valueOf(o.renderDistance().get()));
            p.setProperty("simulation", String.valueOf(o.simulationDistance().get()));
            AqualisConfig.write(f, p);
            o.graphicsPreset().set(GraphicsPreset.FAST);
            o.cloudStatus().set(CloudStatus.OFF);
            o.particles().set(ParticleStatus.DECREASED);
            o.entityShadows().set(false);
            o.biomeBlendRadius().set(0);
            o.renderDistance().set(Math.min(o.renderDistance().get(), 8));
            o.simulationDistance().set(Math.min(o.simulationDistance().get(), 6));
            o.save();
            System.out.println("[Aqualis Client] FPS boost on");
        } else if (!AqualisConfig.boost && saved) {
            Properties p = AqualisConfig.read(f);
            try {
                o.graphicsPreset().set(GraphicsPreset.valueOf(p.getProperty("graphics", "FANCY")));
                o.cloudStatus().set(CloudStatus.valueOf(p.getProperty("clouds", "FANCY")));
                o.particles().set(ParticleStatus.valueOf(p.getProperty("particles", "ALL")));
                o.entityShadows().set(Boolean.parseBoolean(p.getProperty("shadows", "true")));
                o.biomeBlendRadius().set(Integer.parseInt(p.getProperty("blend", "2")));
                o.renderDistance().set(Integer.parseInt(p.getProperty("render", "12")));
                o.simulationDistance().set(Integer.parseInt(p.getProperty("simulation", "12")));
            } catch (RuntimeException e) {
                System.out.println("[Aqualis Client] couldn't restore some settings: " + e);
            }
            o.save();
            try { Files.deleteIfExists(f); } catch (java.io.IOException ignored) { }
            System.out.println("[Aqualis Client] FPS boost off, settings restored");
        }
    }
}
