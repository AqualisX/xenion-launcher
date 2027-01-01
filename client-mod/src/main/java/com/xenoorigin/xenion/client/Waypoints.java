package com.xenoorigin.xenion.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.io.IOException;
import java.net.URLDecoder;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Waypoints: named points with a colour and an icon, kept per world (single player) or server, and per dimension.
 * {@link WaypointBeam} draws their light in the world and {@link WaypointHud} their labels and the arrows at the
 * edge of the screen. A "Death" point is set when you die.
 *
 * Nothing about the world is revealed: only points the player set themselves are shown.
 * The launcher's Client menu manages them through {@link CommandLink} ("wp ..." commands) and receives the
 * list as "wps" packets (see {@link #report}).
 */
public final class Waypoints {
    /** Field of view the world was last drawn with (set from GameRendererMixin, includes zoom). */
    public static volatile float lastFov = 0f;
    /** The launcher's waypoint list is open: send the list twice a second until this time. */
    private static volatile long watchUntil = 0;

    static final int MAX_PER_WORLD = 100;
    private static final double ARRIVE = 4, LEAVE = 8;
    /** The icons a point can have, in the order of textures/gui/waypoints.png (made by art/gen_icons.py). */
    static final List<String> ICONS = List.of("pin", "flag", "home", "bed", "chest", "mine", "farm", "animals", "tree", "water", "castle", "battle", "portal", "star", "death");

    static final class Point {
        int id; String world; String dim; String name; int x, y, z; int color; boolean on = true; boolean death; String icon = "pin";
    }

    private static final List<Point> points = new ArrayList<>();
    private static boolean loaded = false;
    private static int nextId = 1;
    /** id -> is the player at the point now (for "arrived" messages). */
    private static final Map<Integer, Boolean> near = new HashMap<>();
    private static String lastWorld = "";
    private static boolean wasDead = false;
    private static long lastReport = 0;

    private Waypoints() {}

    // ================================================================ world identity

    /** "sp:<save folder>" or "mp:<server address>"; null outside a world. */
    static String worldKey(Minecraft mc) {
        if (mc.level == null) return null;
        IntegratedServer sp = mc.getSingleplayerServer();
        if (sp != null) {
            Path p = sp.getWorldPath(LevelResource.ROOT).toAbsolutePath().normalize();
            return "sp:" + (p.getFileName() == null ? "world" : p.getFileName().toString());
        }
        if (mc.getCurrentServer() != null) return "mp:" + mc.getCurrentServer().ip.trim().toLowerCase(Locale.ROOT);
        return "mp:unknown";
    }

    private static Object keyLevel;
    private static String key;

    /** {@link #worldKey}, worked out once per world: it is asked for every frame. */
    private static String here(Minecraft mc) {
        if (mc.level != keyLevel || key == null) { keyLevel = mc.level; key = worldKey(mc); }
        return key;
    }

    static String worldLabel(Minecraft mc) {
        IntegratedServer sp = mc.getSingleplayerServer();
        if (sp != null) return sp.getWorldData().getLevelName();
        if (mc.getCurrentServer() != null) return mc.getCurrentServer().name;
        return "Server";
    }

    static String dim(Minecraft mc) { return mc.level.dimension().identifier().toString(); }

    // ================================================================ storage

    private static Path file() { return AqualisConfig.dir().resolve("aqualis-waypoints.txt"); }

    private static void ensureLoaded() {
        if (loaded) return;
        loaded = true;
        points.clear();
        try {
            if (!Files.isRegularFile(file())) return;
            for (String line : Files.readAllLines(file(), StandardCharsets.UTF_8)) {
                Point p = parseLine(line);
                if (p != null) { points.add(p); nextId = Math.max(nextId, p.id + 1); }
            }
        } catch (IOException | RuntimeException ignored) { }
    }

    static Point parseLine(String line) {
        String[] f = line.split("\t");
        if (f.length != 10 && f.length != 11) return null; // 10: saved before points had icons
        try {
            Point p = new Point();
            p.id = Integer.parseInt(f[0]);
            p.world = dec(f[1]);
            p.dim = f[2];
            p.name = cleanName(dec(f[3]));
            p.x = Integer.parseInt(f[4]); p.y = Integer.parseInt(f[5]); p.z = Integer.parseInt(f[6]);
            p.color = Integer.parseInt(f[7], 16) & 0xFFFFFF;
            p.on = f[8].equals("1");
            p.death = f[9].equals("1");
            p.icon = f.length == 11 ? icon(f[10]) : p.death ? "death" : "pin";
            return p.name.isEmpty() ? null : p;
        } catch (RuntimeException e) { return null; }
    }

    static String line(Point p) {
        return p.id + "\t" + enc(p.world) + "\t" + p.dim + "\t" + enc(p.name) + "\t" + p.x + "\t" + p.y + "\t" + p.z + "\t"
                + String.format(Locale.ROOT, "%06x", p.color) + "\t" + (p.on ? "1" : "0") + "\t" + (p.death ? "1" : "0") + "\t" + p.icon;
    }

    private static void save() {
        StringBuilder b = new StringBuilder();
        for (Point p : points) b.append(line(p)).append('\n');
        try {
            Files.createDirectories(file().getParent());
            Path tmp = file().resolveSibling("aqualis-waypoints.txt.part");
            Files.writeString(tmp, b.toString(), StandardCharsets.UTF_8);
            Files.move(tmp, file(), java.nio.file.StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException ignored) { }
        lastReport = 0; // tell the launcher right away
    }

    static String enc(String s) { return URLEncoder.encode(s, StandardCharsets.UTF_8); }

    static String dec(String s) {
        try { return URLDecoder.decode(s, StandardCharsets.UTF_8); } catch (IllegalArgumentException e) { return ""; }
    }

    /** No control characters, at most 32 characters. */
    static String cleanName(String s) {
        StringBuilder b = new StringBuilder();
        s.codePoints().filter(c -> !Character.isISOControl(c)).limit(32).forEach(b::appendCodePoint);
        return b.toString().trim();
    }

    private static List<Point> inWorld(String world) {
        List<Point> out = new ArrayList<>();
        for (Point p : points) if (p.world.equals(world)) out.add(p);
        return out;
    }

    private static Point byId(String world, int id) {
        for (Point p : points) if (p.id == id && p.world.equals(world)) return p;
        return null;
    }

    private static Point add(String world, String dim, String name, int x, int y, int z, int color, String icon, boolean death) {
        if (inWorld(world).size() >= MAX_PER_WORLD) return null;
        Point p = new Point();
        p.id = nextId++; p.world = world; p.dim = dim; p.name = name; p.x = x; p.y = y; p.z = z; p.color = color; p.icon = icon; p.death = death;
        points.add(p);
        save();
        return p;
    }

    // ================================================================ commands (game thread)

    /** "wp here <color> <name> [icon]", "wp look <color> <name> [icon]", "wp at <x> <y> <z> <color> <name> [icon]",
     *  "wp on <id> <0|1>", "wp all <0|1>", "wp name <id> <name>", "wp color <id> <color>", "wp icon <id> <icon>",
     *  "wp move <id>" (to where you stand), "wp del <id>", "wp watch <0|1>". Names are URL-encoded. */
    static void command(String[] w) {
        Minecraft mc = Minecraft.getInstance();
        ensureLoaded();
        if (w.length >= 1 && w[0].equals("watch")) {
            watchUntil = w.length >= 2 && w[1].equals("1") ? System.currentTimeMillis() + 3000 : 0;
            lastReport = 0;
            return;
        }
        String world = here(mc);
        if (world == null || mc.player == null || w.length < 2) return;
        try {
            switch (w[0]) {
                case "here": {
                    if (w.length != 3 && w.length != 4) return;
                    BlockPos b = mc.player.blockPosition();
                    added(mc, add(world, dim(mc), nameOr(w[2], world), b.getX(), b.getY(), b.getZ(), color(w[1]), w.length == 4 ? icon(w[3]) : "pin", false));
                    break;
                }
                case "look": {
                    if (w.length != 3 && w.length != 4) return;
                    HitResult hit = mc.player.pick(256.0, 1f, false);
                    if (!(hit instanceof BlockHitResult bh) || hit.getType() != HitResult.Type.BLOCK) {
                        Compat.note(mc, Component.literal("Look at a block first"), false);
                        return;
                    }
                    BlockPos b = bh.getBlockPos();
                    added(mc, add(world, dim(mc), nameOr(w[2], world), b.getX(), b.getY(), b.getZ(), color(w[1]), w.length == 4 ? icon(w[3]) : "pin", false));
                    break;
                }
                case "at": {
                    if (w.length != 6 && w.length != 7) return;
                    int x = coord(w[1]), y = coord(w[2]), z = coord(w[3]);
                    added(mc, add(world, dim(mc), nameOr(w[5], world), x, y, z, color(w[4]), w.length == 7 ? icon(w[6]) : "pin", false));
                    break;
                }
                case "on": { Point p = byId(world, Integer.parseInt(w[1])); if (p != null && w.length == 3) { p.on = w[2].equals("1"); save(); } break; }
                case "name": {
                    Point p = byId(world, Integer.parseInt(w[1]));
                    if (p != null && w.length == 3) { String n = cleanName(dec(w[2])); if (!n.isEmpty()) { p.name = n; save(); } }
                    break;
                }
                case "color": { Point p = byId(world, Integer.parseInt(w[1])); if (p != null && w.length == 3) { p.color = color(w[2]); save(); } break; }
                case "icon": { Point p = byId(world, Integer.parseInt(w[1])); if (p != null && w.length == 3) { p.icon = icon(w[2]); save(); } break; }
                case "all": { for (Point p : inWorld(world)) p.on = w[1].equals("1"); save(); break; }
                case "move": {
                    Point p = byId(world, Integer.parseInt(w[1]));
                    if (p == null) return;
                    BlockPos b = mc.player.blockPosition();
                    p.x = b.getX(); p.y = b.getY(); p.z = b.getZ(); p.dim = dim(mc);
                    near.put(p.id, true);
                    save();
                    Compat.note(mc, Component.literal("Moved here: " + p.name), false);
                    break;
                }
                case "del": { Point p = byId(world, Integer.parseInt(w[1])); if (p != null) { points.remove(p); near.remove(p.id); save(); } break; }
                default: break;
            }
        } catch (RuntimeException ignored) { }
    }

    private static void added(Minecraft mc, Point p) {
        Compat.note(mc, Component.literal(p == null ? "Too many waypoints in this world" : "Waypoint set: " + p.name), false);
        if (p != null && mc.player != null) near.put(p.id, mc.player.position().distanceTo(center(p)) < ARRIVE);
    }

    private static String nameOr(String encoded, String world) {
        String n = encoded.equals("-") ? "" : cleanName(dec(encoded));
        return n.isEmpty() ? "Point " + (inWorld(world).size() + 1) : n;
    }

    static int color(String hex) {
        if (!hex.matches("[0-9a-fA-F]{6}")) return 0x3AA8FF;
        return Integer.parseInt(hex, 16);
    }

    static String icon(String s) { return ICONS.contains(s) ? s : "pin"; }

    static int coord(String s) {
        int v = Integer.parseInt(s);
        if (Math.abs(v) > 30_000_000) throw new IllegalArgumentException("out of the world");
        return v;
    }

    // ================================================================ report to the launcher

    /** "wps <world> <dim> <x> <y> <z> <way you look>" then one line per point: "id name x y z color on death dim distance icon". */
    static String report(Minecraft mc, String world) {
        StringBuilder b = new StringBuilder("wps ").append(enc(worldLabel(mc))).append(' ').append(dim(mc));
        BlockPos me = mc.player.blockPosition();
        b.append(' ').append(me.getX()).append(' ').append(me.getY()).append(' ').append(me.getZ()).append(' ').append(Math.round(mc.player.getYRot()));
        String dim = dim(mc);
        for (Point p : inWorld(world)) {
            long d = p.dim.equals(dim) ? Math.round(mc.player.position().distanceTo(center(p))) : -1;
            b.append('\n').append(p.id).append(' ').append(enc(p.name)).append(' ').append(p.x).append(' ').append(p.y).append(' ').append(p.z)
                    .append(' ').append(String.format(Locale.ROOT, "%06x", p.color)).append(' ').append(p.on ? 1 : 0).append(' ').append(p.death ? 1 : 0)
                    .append(' ').append(p.dim).append(' ').append(d).append(' ').append(p.icon);
        }
        return b.toString();
    }

    // ================================================================ every frame

    static Vec3 center(Point p) { return new Vec3(p.x + 0.5, p.y + 0.5, p.z + 0.5); }

    static boolean opt(String key) { return !"off".equals(AqualisConfig.str(key, "on")); }

    /** The points to draw now, or none: switched on, in this world and this dimension. */
    static List<Point> shown(Minecraft mc) {
        if (mc.player == null || mc.level == null || !AqualisConfig.on("waypoints") || Compat.hudHidden(mc) || mc.player.isDeadOrDying()) return List.of();
        ensureLoaded();
        String world = here(mc), dim = dim(mc);
        List<Point> out = new ArrayList<>();
        for (Point p : points) if (p.on && p.world.equals(world) && p.dim.equals(dim)) out.add(p);
        return out;
    }

    /** Once per frame: the "Death" point, the list for the launcher, and "Arrived". */
    static void frame(Minecraft mc) {
        if (mc.player == null || mc.level == null) { wasDead = false; return; }
        ensureLoaded();
        String world = here(mc);
        if (world == null) return;
        if (!world.equals(lastWorld)) { lastWorld = world; near.clear(); }

        // a "Death" point where you died (one per world, the newest)
        boolean dead = mc.player.isDeadOrDying();
        if (dead && !wasDead && AqualisConfig.on("waypoints") && opt("wp_death")) {
            points.removeIf(p -> p.death && p.world.equals(world));
            BlockPos b = mc.player.blockPosition();
            add(world, dim(mc), "Death", b.getX(), b.getY(), b.getZ(), 0xFF5555, "death", true);
        }
        wasDead = dead;

        long now = System.currentTimeMillis();
        if (now < watchUntil && now - lastReport > 500) { lastReport = now; FpsMeter.send(report(mc, world)); }

        boolean arrive = opt("wp_arrive");
        for (Point p : shown(mc)) {
            double dist = mc.player.position().distanceTo(center(p));
            Boolean was = near.get(p.id);
            boolean isNear = was == null ? dist < ARRIVE : (was ? dist < LEAVE : dist < ARRIVE);
            if (was != null && !was && isNear && arrive) Compat.note(mc, Component.literal("Arrived: " + p.name), false);
            near.put(p.id, isNear);
        }
    }
}
