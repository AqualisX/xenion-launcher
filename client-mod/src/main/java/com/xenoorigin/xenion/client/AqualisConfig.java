package com.xenoorigin.xenion.client;

import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.Properties;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The player's Aqualis Client choices. The launcher writes config/aqualis-client.properties before
 * the game starts and changes values live through {@link CommandLink}. Missing keys mean "off".
 * Toggles are "1"/"0"; choices are short words such as "plus" or "60"; HUD positions are "x,y,scale".
 */
public final class AqualisConfig {
    private static final Map<String, String> values = new ConcurrentHashMap<>();
    /** Shared secret: only the launcher that started this game knows it (see CommandLink). */
    public static volatile String token = "";

    private AqualisConfig() {}

    static Path dir() { return FabricLoader.getInstance().getConfigDir(); }

    public static void load() {
        Properties p = read(dir().resolve("aqualis-client.properties"));
        for (String k : p.stringPropertyNames()) {
            if (k.equals("token")) token = p.getProperty(k, "").trim();
            else values.put(k, p.getProperty(k, "").trim());
        }
    }

    public static boolean on(String key) { return "1".equals(values.get(key)); }

    public static String str(String key, String def) {
        String v = values.get(key);
        return v == null || v.isEmpty() ? def : v;
    }

    public static int num(String key, int def) {
        try { return Integer.parseInt(str(key, "")); } catch (NumberFormatException e) { return def; }
    }

    /** Sets one value (game thread) and applies anything that changes the game's own options. */
    public static void set(String key, String value) {
        if (key.isEmpty() || key.length() > 48 || value.length() > 64) return;
        String old = values.put(key, value);
        if (value.equals(old)) return;
        switch (key) {
            case "zoom": if (!on("zoom")) Zoom.held = false; break;
            case "freelook": if (!on("freelook")) Freelook.release(); break;
            case "sky_colors": case "skybox": Sky.announce(key); break;
            default: break;
        }
        Tweaks.apply(key);
    }

    static Properties read(Path f) {
        Properties p = new Properties();
        if (Files.isRegularFile(f)) {
            try (Reader r = Files.newBufferedReader(f, StandardCharsets.UTF_8)) { p.load(r); } catch (IOException ignored) { }
        }
        return p;
    }

    static void write(Path f, Properties p) {
        try {
            Files.createDirectories(f.getParent());
            Path tmp = f.resolveSibling(f.getFileName() + ".part");
            try (Writer w = Files.newBufferedWriter(tmp, StandardCharsets.UTF_8)) { p.store(w, "Aqualis Client"); }
            Files.move(tmp, f, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException ignored) { }
    }
}
