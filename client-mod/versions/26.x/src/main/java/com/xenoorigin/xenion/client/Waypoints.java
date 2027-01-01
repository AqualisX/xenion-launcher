package com.xenoorigin.xenion.client;

import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3fc;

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
 * Waypoints: named, coloured points kept per world (single player) or server, and per dimension.
 * They show as a beam of light, a glowing frame around the block when close, a label with the distance,
 * and an arrow at the screen edge when the point is out of view. A "Death" point is set when you die.
 *
 * Everything is drawn on the HUD by projecting the points with the camera, so nothing in the world changes
 * and nothing about the world is revealed: only points the player set themselves are shown.
 * The launcher's Client menu manages them through {@link CommandLink} ("wp ..." commands) and receives the
 * list as "wps" packets (see {@link #report}).
 */
public final class Waypoints {
    /** Field of view the world was last drawn with (set from GameRendererMixin, includes zoom). */
    public static volatile float lastFov = 0f;
    /** The launcher's waypoint list is open: send the list twice a second until this time. */
    private static volatile long watchUntil = 0;

    static final int MAX_PER_WORLD = 100;
    private static final double NEAR = 0.05, ARRIVE = 4, LEAVE = 8, BOX_RANGE = 48;

    static final class Point {
        int id; String world; String dim; String name; int x, y, z; int color; boolean on = true; boolean death;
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
        if (f.length != 10) return null;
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
            return p.name.isEmpty() ? null : p;
        } catch (RuntimeException e) { return null; }
    }

    static String line(Point p) {
        return p.id + "\t" + enc(p.world) + "\t" + p.dim + "\t" + enc(p.name) + "\t" + p.x + "\t" + p.y + "\t" + p.z + "\t"
                + String.format(Locale.ROOT, "%06x", p.color) + "\t" + (p.on ? "1" : "0") + "\t" + (p.death ? "1" : "0");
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

    private static Point add(String world, String dim, String name, int x, int y, int z, int color, boolean death) {
        if (inWorld(world).size() >= MAX_PER_WORLD) return null;
        Point p = new Point();
        p.id = nextId++; p.world = world; p.dim = dim; p.name = name; p.x = x; p.y = y; p.z = z; p.color = color; p.death = death;
        points.add(p);
        save();
        return p;
    }

    // ================================================================ commands (game thread)

    /** "wp here <color> <name>", "wp look <color> <name>", "wp at <x> <y> <z> <color> <name>", "wp on <id> <0|1>",
     *  "wp name <id> <name>", "wp color <id> <color>", "wp del <id>", "wp watch <0|1>". Names are URL-encoded. */
    static void command(String[] w) {
        Minecraft mc = Minecraft.getInstance();
        ensureLoaded();
        if (w.length >= 1 && w[0].equals("watch")) {
            watchUntil = w.length >= 2 && w[1].equals("1") ? System.currentTimeMillis() + 3000 : 0;
            lastReport = 0;
            return;
        }
        String world = worldKey(mc);
        if (world == null || mc.player == null || w.length < 2) return;
        try {
            switch (w[0]) {
                case "here": {
                    if (w.length != 3) return;
                    BlockPos b = mc.player.blockPosition();
                    added(mc, add(world, dim(mc), nameOr(w[2], world), b.getX(), b.getY(), b.getZ(), color(w[1]), false));
                    break;
                }
                case "look": {
                    if (w.length != 3) return;
                    HitResult hit = mc.player.pick(256.0, 1f, false);
                    if (!(hit instanceof BlockHitResult bh) || hit.getType() != HitResult.Type.BLOCK) {
                        mc.gui.hud.setOverlayMessage(Component.literal("Look at a block first"), false);
                        return;
                    }
                    BlockPos b = bh.getBlockPos();
                    added(mc, add(world, dim(mc), nameOr(w[2], world), b.getX(), b.getY(), b.getZ(), color(w[1]), false));
                    break;
                }
                case "at": {
                    if (w.length != 6) return;
                    int x = coord(w[1]), y = coord(w[2]), z = coord(w[3]);
                    added(mc, add(world, dim(mc), nameOr(w[5], world), x, y, z, color(w[4]), false));
                    break;
                }
                case "on": { Point p = byId(world, Integer.parseInt(w[1])); if (p != null && w.length == 3) { p.on = w[2].equals("1"); save(); } break; }
                case "name": {
                    Point p = byId(world, Integer.parseInt(w[1]));
                    if (p != null && w.length == 3) { String n = cleanName(dec(w[2])); if (!n.isEmpty()) { p.name = n; save(); } }
                    break;
                }
                case "color": { Point p = byId(world, Integer.parseInt(w[1])); if (p != null && w.length == 3) { p.color = color(w[2]); save(); } break; }
                case "del": { Point p = byId(world, Integer.parseInt(w[1])); if (p != null) { points.remove(p); near.remove(p.id); save(); } break; }
                default: break;
            }
        } catch (RuntimeException ignored) { }
    }

    private static void added(Minecraft mc, Point p) {
        mc.gui.hud.setOverlayMessage(Component.literal(p == null ? "Too many waypoints in this world" : "Waypoint set: " + p.name), false);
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

    static int coord(String s) {
        int v = Integer.parseInt(s);
        if (Math.abs(v) > 30_000_000) throw new IllegalArgumentException("out of the world");
        return v;
    }

    // ================================================================ report to the launcher

    /** "wps <world> <dim> <x> <y> <z>" then one line per point: "id name x y z color on death dim distance". */
    static String report(Minecraft mc, String world) {
        StringBuilder b = new StringBuilder("wps ").append(enc(worldLabel(mc))).append(' ').append(dim(mc));
        BlockPos me = mc.player.blockPosition();
        b.append(' ').append(me.getX()).append(' ').append(me.getY()).append(' ').append(me.getZ());
        String dim = dim(mc);
        for (Point p : inWorld(world)) {
            long d = p.dim.equals(dim) ? Math.round(mc.player.position().distanceTo(center(p))) : -1;
            b.append('\n').append(p.id).append(' ').append(enc(p.name)).append(' ').append(p.x).append(' ').append(p.y).append(' ').append(p.z)
                    .append(' ').append(String.format(Locale.ROOT, "%06x", p.color)).append(' ').append(p.on ? 1 : 0).append(' ').append(p.death ? 1 : 0)
                    .append(' ').append(p.dim).append(' ').append(d);
        }
        return b.toString();
    }

    // ================================================================ every frame

    private static Vec3 center(Point p) { return new Vec3(p.x + 0.5, p.y + 0.5, p.z + 0.5); }

    public static void render(GuiGraphicsExtractor g) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null) { wasDead = false; return; }
        ensureLoaded();
        String world = worldKey(mc);
        if (world == null) return;
        if (!world.equals(lastWorld)) { lastWorld = world; near.clear(); }
        String dim = dim(mc);

        // a "Death" point where you died (one per world, the newest)
        boolean dead = mc.player.isDeadOrDying();
        if (dead && !wasDead && AqualisConfig.on("waypoints") && !"off".equals(AqualisConfig.str("wp_death", "on"))) {
            points.removeIf(p -> p.death && p.world.equals(world));
            BlockPos b = mc.player.blockPosition();
            add(world, dim, "Death", b.getX(), b.getY(), b.getZ(), 0xFF5555, true);
        }
        wasDead = dead;

        long now = System.currentTimeMillis();
        if (now < watchUntil && now - lastReport > 500) { lastReport = now; FpsMeter.send(report(mc, world)); }

        if (!AqualisConfig.on("waypoints") || mc.gui.hud.isHidden() || dead) return;
        Camera cam = mc.gameRenderer.mainCamera();
        View v = new View(cam, lastFov > 1f ? lastFov : mc.options.fov().get(), g.guiWidth(), g.guiHeight());
        boolean beam = !"off".equals(AqualisConfig.str("wp_beam", "on"));
        boolean box = !"off".equals(AqualisConfig.str("wp_box", "on"));
        boolean arrows = !"off".equals(AqualisConfig.str("wp_arrows", "on"));
        boolean arrive = !"off".equals(AqualisConfig.str("wp_arrive", "on"));
        Font font = mc.font;
        Vec3 me = mc.player.position();
        int top = mc.level.getMaxY() + 32;

        // far points first, so near labels sit on top
        List<Point> list = new ArrayList<>();
        for (Point p : points) if (p.on && p.world.equals(world) && p.dim.equals(dim)) list.add(p);
        list.sort((a, b) -> Double.compare(me.distanceToSqr(center(b)), me.distanceToSqr(center(a))));

        for (Point p : list) {
            double dist = me.distanceTo(center(p));
            Boolean was = near.get(p.id);
            boolean isNear = was == null ? dist < ARRIVE : (was ? dist < LEAVE : dist < ARRIVE);
            if (was != null && !was && isNear && arrive) mc.gui.hud.setOverlayMessage(Component.literal("Arrived: " + p.name), false);
            near.put(p.id, isNear);

            int rgb = p.color & 0xFFFFFF;
            if (beam && dist > 2) {
                double cx = p.x + 0.5, cz = p.z + 0.5;
                v.segment(g, cx, p.y + 1, cz, cx, top, cz, 0.35, 0x40000000 | rgb, 1.5f, 12f);
                v.segment(g, cx, p.y + 1, cz, cx, top, cz, 0.1, 0xC0000000 | rgb, 1f, 3f);
            }
            if (box && dist < BOX_RANGE) {
                float pulse = (float) (0.75 + 0.25 * Math.sin(now / 260.0));
                int a = (int) (255 * pulse);
                v.box(g, p.x, p.y, p.z, (a << 24) | rgb);
            }
            label(g, font, v, p, dist, arrows);
        }
    }

    private static String distance(double d) {
        return d >= 1000 ? String.format(Locale.US, "%.1f km", d / 1000) : Math.round(d) + " m";
    }

    private static void label(GuiGraphicsExtractor g, Font font, View v, Point p, double dist, boolean arrows) {
        double[] c = v.toView(p.x + 0.5, p.y + 1.6, p.z + 0.5);
        float[] s = c[2] > NEAR ? v.toScreen(c) : null;
        int m = 18;
        String d = distance(dist);
        int rgb = p.color & 0xFFFFFF;
        if (s != null && s[0] >= m && s[0] <= v.w - m && s[1] >= m && s[1] <= v.h - m) {
            // far points are a little smaller; the one you look at comes forward
            boolean aimed = Math.hypot(s[0] - v.w / 2.0, s[1] - v.h / 2.0) < 36;
            float look = Anim.to("wp." + p.id, aimed ? 1f : 0f, 10f);
            float size = (float) Math.max(0.72, 1.0 - dist / 700.0) + 0.1f * look;
            float tw = Math.max(Draw.width(p.name), Draw.width(d) * 0.8f) + 15;
            Draw.alpha = 0.78f + 0.22f * look;
            g.pose().pushMatrix();
            g.pose().translate(s[0], s[1]);
            g.pose().scale(size, size);
            g.pose().pushMatrix();
            g.pose().translate(0, -3.4f);
            g.pose().rotate((float) Math.PI / 4);
            Draw.round(g, -2.6f, -2.6f, 5.2f, 5.2f, 0, 0xFF000000 | rgb);
            g.pose().popMatrix();
            g.pose().translate(-tw / 2, -28);
            Draw.round(g, 0, 1, tw, 23, 4, 0x24000000);
            Draw.round(g, 0, 0, tw, 23, 4, 0xA6090C12);
            Draw.edge(g, 0, 0, tw, 23, 4, Anim.color(0.35f + 0.4f * look, 0xFF000000 | rgb));
            Draw.bar(g, 4, 4.5f, 2, 14, 0xFF000000 | rgb);
            Draw.text(g, p.name, 10, 4, GlassTheme.mix(0xFF000000 | rgb, 0xFFFFFFFF, 0.35f), false);
            g.pose().translate(10, 13.5f);
            g.pose().scale(0.8f, 0.8f);
            Draw.text(g, d, 0, 0, 0xFFC9CFD8, false);
            g.pose().popMatrix();
            Draw.alpha = 1f;
            return;
        }
        if (!arrows) return;
        // out of view: an arrow at the edge of the screen pointing to it
        double dx = c[0] / v.tanX, dy = -c[1] / v.tanY;
        if (c[2] < 0 && Math.abs(dx) < 1e-3 && Math.abs(dy) < 1e-3) dy = 1; // right behind you
        double len = Math.hypot(dx, dy);
        if (len < 1e-6) return;
        dx /= len; dy /= len;
        double hw = v.w / 2.0 - m, hh = v.h / 2.0 - m;
        double t = Math.min(Math.abs(dx) > 1e-6 ? hw / Math.abs(dx) : Double.MAX_VALUE, Math.abs(dy) > 1e-6 ? hh / Math.abs(dy) : Double.MAX_VALUE);
        float ax = (float) (v.w / 2.0 + dx * t), ay = (float) (v.h / 2.0 + dy * t);
        g.pose().pushMatrix();
        g.pose().translate(ax, ay);
        g.pose().rotate((float) Math.atan2(dy, dx));
        float nudge = Anim.still() ? 0f : 1.4f * (float) Math.sin(System.currentTimeMillis() / 320.0); // points the way
        Draw.mark(g, "arrow", nudge, 0, 17, 0x66000000);
        Draw.mark(g, "arrow", nudge, 0, 14, 0xFF000000 | rgb);
        g.pose().popMatrix();
        float tw = Draw.width(p.name) + 5 + Draw.width(d) * 0.8f;
        float tx = (float) (ax - dx * 17 - (dx > 0.3 ? tw : dx < -0.3 ? 0 : tw / 2.0));
        float ty = (float) (ay - dy * 17 - 4);
        tx = Math.max(6, Math.min(v.w - tw - 6, tx));
        ty = Math.max(4, Math.min(v.h - 12, ty));
        Draw.panel(g, tx - 5, ty - 3, tw + 10, 13);
        Draw.text(g, p.name, tx, ty, 0xFFFFFFFF, false);
        g.pose().pushMatrix();
        g.pose().translate(tx + Draw.width(p.name) + 5, ty + 0.9f);
        g.pose().scale(0.8f, 0.8f);
        Draw.text(g, d, 0, 0, 0xFFC9CFD8, false);
        g.pose().popMatrix();
    }

    /** Projects world points to the GUI with the camera the world was drawn with. */
    static final class View {
        final double cx, cy, cz, tanX, tanY;
        final float fx, fy, fz, ux, uy, uz, lx, ly, lz;
        final int w, h;

        View(Camera cam, double fovDeg, int w, int h) {
            Vec3 p = cam.position();
            cx = p.x; cy = p.y; cz = p.z;
            Vector3fc f = cam.forwardVector(), u = cam.upVector(), l = cam.leftVector();
            fx = f.x(); fy = f.y(); fz = f.z(); ux = u.x(); uy = u.y(); uz = u.z(); lx = l.x(); ly = l.y(); lz = l.z();
            this.w = w; this.h = h;
            tanY = Math.tan(Math.toRadians(fovDeg) / 2);
            tanX = tanY * w / (double) Math.max(1, h);
        }

        /** {right, up, forward} in blocks. */
        double[] toView(double x, double y, double z) {
            double dx = x - cx, dy = y - cy, dz = z - cz;
            return new double[]{-(dx * lx + dy * ly + dz * lz), dx * ux + dy * uy + dz * uz, dx * fx + dy * fy + dz * fz};
        }

        float[] toScreen(double[] v) {
            double nx = v[0] / (v[2] * tanX), ny = v[1] / (v[2] * tanY);
            return new float[]{(float) ((nx + 1) / 2 * w), (float) ((1 - ny) / 2 * h)};
        }

        /** A line in the world with a width in blocks (kept between [minPx] and [maxPx] on screen). */
        void segment(GuiGraphicsExtractor g, double x1, double y1, double z1, double x2, double y2, double z2, double widthBlocks, int argb, float minPx, float maxPx) {
            double[] a = toView(x1, y1, z1), b = toView(x2, y2, z2);
            if (a[2] < NEAR && b[2] < NEAR) return;
            if (a[2] < NEAR) a = cut(b, a); else if (b[2] < NEAR) b = cut(a, b);
            float[] sa = toScreen(a), sb = toScreen(b);
            double nearest = Math.min(a[2], b[2]);
            float px = (float) Math.max(minPx, Math.min(maxPx, widthBlocks / (nearest * tanX) * w / 2));
            line(g, sa[0], sa[1], sb[0], sb[1], px, argb);
        }

        /** The 12 edges of a block. */
        void box(GuiGraphicsExtractor g, int x, int y, int z, int argb) {
            double e = 0.002;
            double[][] c = new double[8][];
            for (int i = 0; i < 8; i++) c[i] = new double[]{x - e + ((i & 1) != 0 ? 1 + 2 * e : 0), y - e + ((i & 2) != 0 ? 1 + 2 * e : 0), z - e + ((i & 4) != 0 ? 1 + 2 * e : 0)};
            int[][] edges = {{0, 1}, {2, 3}, {4, 5}, {6, 7}, {0, 2}, {1, 3}, {4, 6}, {5, 7}, {0, 4}, {1, 5}, {2, 6}, {3, 7}};
            for (int[] ed : edges) {
                double[] a = c[ed[0]], b = c[ed[1]];
                segment(g, a[0], a[1], a[2], b[0], b[1], b[2], 0.04, argb, 1f, 3f);
            }
        }

        /** Moves the point behind the camera forward to the near plane, along the line from [front]. */
        private static double[] cut(double[] front, double[] back) {
            double t = (front[2] - NEAR) / (front[2] - back[2]);
            return new double[]{front[0] + (back[0] - front[0]) * t, front[1] + (back[1] - front[1]) * t, NEAR};
        }

        private static void line(GuiGraphicsExtractor g, float x1, float y1, float x2, float y2, float width, int argb) {
            // soft edges: the line itself is about half as wide as the picture of it
            Draw.glow(g, x1, y1, x2, y2, Math.max(1.6f, width * 1.8f), argb);
        }
    }
}
