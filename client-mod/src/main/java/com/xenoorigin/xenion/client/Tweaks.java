package com.xenoorigin.xenion.client;

import com.xenoorigin.xenion.client.mixin.OptionInstanceAccessor;
import net.minecraft.client.CloudStatus;
import net.minecraft.client.GraphicsPreset;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.minecraft.server.level.ParticleStatus;

import java.nio.file.Path;
import java.util.Properties;

/**
 * Tools that change the game's own options: Toggle sprint, FPS boost, Fullbright, No hurt shake,
 * FPS cap and Particle limit. Before changing an option the player's value is saved
 * (config/aqualis-boost-backup.properties) and it is put back when the tool is turned off.
 * Runs on the game thread only.
 */
public final class Tweaks {
    private static boolean applied = false;
    private static Properties backup;

    private Tweaks() {}

    private static Path backupFile() { return AqualisConfig.dir().resolve("aqualis-boost-backup.properties"); }

    private static Properties backup() {
        if (backup == null) {
            backup = AqualisConfig.read(backupFile());
            // 1.1.0 wrote FPS boost's backup without a prefix
            if (backup.getProperty("graphics") != null && backup.getProperty("boost.saved") == null) {
                for (String k : new String[]{"graphics", "clouds", "particles", "shadows", "blend", "render", "simulation"}) {
                    String v = backup.getProperty(k);
                    backup.remove(k);
                    if (v != null) backup.setProperty("boost." + k, v);
                }
                backup.setProperty("boost.saved", "1");
            }
        }
        return backup;
    }

    static boolean saved(String f) { return "1".equals(backup().getProperty(f + ".saved")); }
    static String saved(String f, String k, String def) { return backup().getProperty(f + "." + k, def); }

    static void save(String f, String... kv) {
        Properties b = backup();
        for (int i = 0; i + 1 < kv.length; i += 2) b.setProperty(f + "." + kv[i], kv[i + 1]);
        b.setProperty(f + ".saved", "1");
        AqualisConfig.write(backupFile(), b);
    }

    static void drop(String f) {
        Properties b = backup();
        b.stringPropertyNames().stream().filter(k -> k.startsWith(f + ".")).forEach(b::remove);
        AqualisConfig.write(backupFile(), b);
    }

    /** First frame in the game: apply what the launcher asked for. */
    public static void ensureApplied() {
        if (applied || Minecraft.getInstance().options == null) return;
        applied = true;
        sprint(); boost(); fullbright(); tilt(); fpsCap(); particles(); HitColor.apply();
    }

    /** A value changed while playing. */
    public static void apply(String key) {
        if (!applied) return;
        switch (key) {
            case "toggle_sprint": sprint(); break;
            case "boost": boost(); particles(); break;
            case "fullbright": fullbright(); break;
            case "no_hurt_cam": tilt(); break;
            case "fps_cap": case "fps_cap_value": fpsCap(); break;
            case "particle_limit": case "particle_level": particles(); break;
            case "hit_color": case "hit_color_value": HitColor.apply(); break;
            case "bigger_gui": case "gui_boost": BigGui.refresh(); break;
            default: break;
        }
    }

    private static Options options() { return Minecraft.getInstance().options; }

    static void sprint() {
        Options o = options();
        boolean want = AqualisConfig.on("toggle_sprint");
        if (o.toggleSprint().get() != want) { o.toggleSprint().set(want); o.save(); }
    }

    /** FPS boost never draws further than this many chunks. */
    static final int BOOST_VIEW = 8;
    private static final int BOOST_SIMULATION = 6;
    /** Raise when boost() changes more settings, so it is applied again over what an older version saved. */
    private static final String BOOST_VERSION = "2";

    /**
     * FPS boost's graphics: everything only ever goes down. (The game's own Fast preset is not used: it sets the view to 8
     * chunks and things to 75%, which is more than what a light phone has.) From here {@link FpsBoost} takes over.
     */
    static void boost() {
        Options o = options();
        boolean on = AqualisConfig.on("boost");
        if (on) {
            steady();
            if (!saved("boost")) {
                save("boost", "graphics", "CUSTOM", "clouds", o.cloudStatus().get().name(),
                        "particles", o.particles().get().name(), "shadows", String.valueOf(o.entityShadows().get()),
                        "blend", String.valueOf(o.biomeBlendRadius().get()), "render", String.valueOf(o.renderDistance().get()),
                        "simulation", String.valueOf(o.simulationDistance().get()), "entity", String.valueOf(o.entityDistanceScaling().get()),
                        "leaves", String.valueOf(o.cutoutLeaves().get()), "transparency", String.valueOf(o.improvedTransparency().get()), "v", BOOST_VERSION);
            } else if (!BOOST_VERSION.equals(saved("boost", "v", "1"))) save("boost", "v", BOOST_VERSION);
            else return;
            o.cloudStatus().set(CloudStatus.OFF);
            if (o.particles().get() == ParticleStatus.ALL) o.particles().set(ParticleStatus.DECREASED);
            o.entityShadows().set(false);
            o.biomeBlendRadius().set(0);
            o.cutoutLeaves().set(false);
            o.improvedTransparency().set(false);
            o.renderDistance().set(Math.min(whole(saved("boost", "render", ""), o.renderDistance().get()), BOOST_VIEW));
            o.simulationDistance().set(Math.min(whole(saved("boost", "simulation", ""), o.simulationDistance().get()), BOOST_SIMULATION));
            o.save();
        } else if (saved("boost")) {
            try {
                GraphicsPreset before = GraphicsPreset.valueOf(saved("boost", "graphics", "CUSTOM"));
                if (before != GraphicsPreset.CUSTOM) o.graphicsPreset().set(before);
                o.cloudStatus().set(CloudStatus.valueOf(saved("boost", "clouds", "FANCY")));
                o.particles().set(ParticleStatus.valueOf(saved("boost", "particles", "ALL")));
                o.entityShadows().set(Boolean.parseBoolean(saved("boost", "shadows", "true")));
                o.biomeBlendRadius().set(Integer.parseInt(saved("boost", "blend", "2")));
                o.renderDistance().set(Integer.parseInt(saved("boost", "render", "12")));
                o.simulationDistance().set(Integer.parseInt(saved("boost", "simulation", "12")));
                o.entityDistanceScaling().set(Double.parseDouble(saved("boost", "entity", "1.0")));
                o.cutoutLeaves().set(Boolean.parseBoolean(saved("boost", "leaves", "true")));
                o.improvedTransparency().set(Boolean.parseBoolean(saved("boost", "transparency", "false")));
            } catch (RuntimeException e) {
                System.out.println("[Fenix Client] couldn't restore some settings: " + e);
            }
            o.save();
            drop("boost");
        } else steady();
    }

    /** Steady FPS was a tool of its own before it became part of FPS boost: if it still holds your view distance, it comes back first. */
    private static void steady() {
        if (!saved("steady")) return;
        Options o = options();
        try {
            o.renderDistance().set(Integer.parseInt(saved("steady", "render", "12")));
            o.entityDistanceScaling().set(Double.parseDouble(saved("steady", "entity", "1.0")));
            o.save();
        } catch (RuntimeException ignored) { }
        drop("steady");
    }

    private static int whole(String s, int other) { try { return Integer.parseInt(s); } catch (NumberFormatException e) { return other; } }

    private static double gamma = -1, gammaTo;
    private static boolean gammaDone;

    /** Fullbright: the world brightens over half a second, and dims back to your own setting when turned off. */
    static void fullbright() {
        Options o = options();
        if (AqualisConfig.on("fullbright")) {
            if (!saved("gamma")) save("gamma", "value", String.valueOf(Math.min(1.0, o.gamma().get())));
            glide(o.gamma().get(), 16.0, false);
        } else if (saved("gamma")) {
            double v;
            try { v = Double.parseDouble(saved("gamma", "value", "0.5")); } catch (NumberFormatException e) { v = 0.5; }
            glide(o.gamma().get(), Math.max(0.0, Math.min(1.0, v)), true);
        }
    }

    private static void glide(double from, double to, boolean done) { gamma = Math.max(0.05, from); gammaTo = to; gammaDone = done; }

    /** Every frame: moves what is on its way to a new value. */
    @SuppressWarnings("unchecked")
    static void frame() {
        if (gamma < 0) return;
        double goal = Math.max(0.05, gammaTo);
        // by ratio, because most of what you see changes at the low end
        gamma *= Math.pow(goal / gamma, Anim.still() ? 1 : 1 - Math.exp(-Anim.dt * 7));
        boolean there = Math.abs(gamma / goal - 1) < 0.01;
        // above the slider's range on purpose; set() would refuse it
        ((OptionInstanceAccessor<Double>) (Object) options().gamma()).aqualis$setValue(there ? gammaTo : gamma);
        if (!there) return;
        gamma = -1;
        if (gammaDone) drop("gamma");
    }

    static void tilt() {
        Options o = options();
        boolean on = AqualisConfig.on("no_hurt_cam");
        if (on) {
            if (!saved("tilt")) save("tilt", "value", String.valueOf(o.damageTiltStrength().get()));
            if (o.damageTiltStrength().get() != 0.0) { o.damageTiltStrength().set(0.0); o.save(); }
        } else if (saved("tilt")) {
            try { o.damageTiltStrength().set(Double.parseDouble(saved("tilt", "value", "1.0"))); } catch (RuntimeException ignored) { }
            o.save();
            drop("tilt");
        }
    }

    static void fpsCap() {
        Options o = options();
        boolean on = AqualisConfig.on("fps_cap");
        if (on) {
            if (!saved("fps")) save("fps", "value", String.valueOf(o.framerateLimit().get()));
            int want = Math.max(10, Math.min(260, AqualisConfig.num("fps_cap_value", 60)));
            if (o.framerateLimit().get() != want) { o.framerateLimit().set(want); o.save(); }
        } else if (saved("fps")) {
            try { o.framerateLimit().set(Integer.parseInt(saved("fps", "value", "120"))); } catch (RuntimeException ignored) { }
            o.save();
            drop("fps");
        }
    }

    static void particles() {
        Options o = options();
        boolean on = AqualisConfig.on("particle_limit");
        if (on) {
            if (!saved("particles")) save("particles", "value", o.particles().get().name());
            ParticleStatus want = "minimal".equals(AqualisConfig.str("particle_level", "less")) ? ParticleStatus.MINIMAL : ParticleStatus.DECREASED;
            if (o.particles().get() != want) { o.particles().set(want); o.save(); }
        } else if (saved("particles")) {
            try { o.particles().set(ParticleStatus.valueOf(saved("particles", "value", "ALL"))); } catch (RuntimeException ignored) { }
            o.save();
            drop("particles");
        }
    }
}
