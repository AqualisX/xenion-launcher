package com.xenoorigin.xenion.client;

import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

/**
 * Which in-game tools are on. Aqualis (the launcher) writes config/aqualis-client.properties before the
 * game starts and changes values live through {@link CommandLink}. Everything is off when the file is missing.
 */
public final class AqualisConfig {
    public static volatile boolean fps, ping, cps, keystrokes, coords, zoom, toggleSprint, boost;
    /** Shared secret: only the launcher that started this game knows it (see CommandLink). */
    public static volatile String token = "";

    private AqualisConfig() {}

    static Path dir() { return FabricLoader.getInstance().getConfigDir(); }

    public static void load() {
        Properties p = read(dir().resolve("aqualis-client.properties"));
        fps = on(p, "fps"); ping = on(p, "ping"); cps = on(p, "cps"); keystrokes = on(p, "keystrokes");
        coords = on(p, "coords"); zoom = on(p, "zoom"); toggleSprint = on(p, "toggle_sprint"); boost = on(p, "boost");
        token = p.getProperty("token", "").trim();
    }

    /** Sets one tool by its key; returns false for an unknown key. */
    public static boolean set(String key, boolean v) {
        switch (key) {
            case "fps": fps = v; return true;
            case "ping": ping = v; return true;
            case "cps": cps = v; return true;
            case "keystrokes": keystrokes = v; return true;
            case "coords": coords = v; return true;
            case "zoom": zoom = v; if (!v) Zoom.held = false; return true;
            case "toggle_sprint": toggleSprint = v; Tweaks.applySprint(); return true;
            case "boost": boost = v; Tweaks.applyBoost(); return true;
            default: return false;
        }
    }

    private static boolean on(Properties p, String k) { return "1".equals(p.getProperty(k, "0").trim()); }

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
