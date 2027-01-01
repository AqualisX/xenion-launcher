package com.xenoorigin.xenion.client;

import com.xenoorigin.xenion.shared.LabelLayout;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3fc;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * The waypoints' labels: an icon in the point's colour, its name and how far it is, over the place itself or, when
 * that is out of view, at the edge of the screen with an arrow. Labels never cover each other (LabelLayout): the one
 * you look at comes first, then the nearest, and those without room show only their icon.
 */
public final class WaypointHud {
    private WaypointHud() {}

    private static final Identifier SHEET = Identifier.fromNamespaceAndPath("xenion-client", "textures/gui/waypoints.png");
    private static final int PX = 64;
    private static final float H = 16, EDGE = 20, BOTTOM = 52;
    private static final int MOST_ARROWS = 6;
    private static final Map<Integer, Boolean> wide = new HashMap<>();

    /** One label this frame. */
    private static final class Tag {
        Waypoints.Point p; double dist; String far; boolean aimed, off; float x, y, dx, dy, size; LabelLayout.Label at;
    }

    public static void render(GuiGraphicsExtractor g) {
        Minecraft mc = Minecraft.getInstance();
        Waypoints.frame(mc);
        List<Waypoints.Point> points = Waypoints.shown(mc);
        if (points.isEmpty()) return;
        View v = new View(Compat.camera(mc), Waypoints.lastFov > 1f ? Waypoints.lastFov : mc.options.fov().get(), g.guiWidth(), g.guiHeight());
        Vec3 me = mc.player.position();
        boolean arrows = Waypoints.opt("wp_arrows");

        List<Tag> tags = new ArrayList<>();
        for (Waypoints.Point p : points) {
            Tag t = new Tag();
            t.p = p; t.dist = me.distanceTo(Waypoints.center(p)); t.far = distance(t.dist);
            if (v.aim(t, p.x + 0.5, p.y + 1.5, p.z + 0.5, arrows)) tags.add(t);
        }
        tags.sort(Comparator.comparing((Tag t) -> !t.aimed).thenComparingDouble(t -> t.dist));
        int edge = 0;
        for (var it = tags.iterator(); it.hasNext(); ) if (it.next().off && ++edge > MOST_ARROWS) it.remove();

        List<LabelLayout.Label> labels = new ArrayList<>();
        for (Tag t : tags) {
            float w = (H + 4 + Draw.width(t.p.name) + 5 + Draw.width(t.far) * 0.85f + 7) * t.size, s = H * t.size;
            float top, w0, s0;
            if (!t.off) { top = t.y - 9 * t.size - s; w0 = t.x - w / 2; s0 = t.x - s / 2; }
            else {
                // the icon stays at the edge and the words go inwards
                top = t.y - s / 2; s0 = t.x - s / 2;
                w0 = t.dx > 0.35f ? t.x + s / 2 - w : t.dx < -0.35f ? s0 : Math.max(EDGE - s / 2, Math.min(v.w - EDGE + s / 2 - w, t.x - w / 2));
            }
            labels.add(t.at = new LabelLayout.Label(w0, w0 + w, s0, s0 + s, top, s, wide.getOrDefault(t.p.id, false)));
        }
        LabelLayout.place(labels, 4, v.h - BOTTOM + H);
        wide.clear();
        for (Tag t : tags) wide.put(t.p.id, t.at.wide);
        for (int i = tags.size() - 1; i >= 0; i--) draw(g, tags.get(i)); // the first one ends up on top
        Draw.alpha = 1f;
    }

    private static void draw(GuiGraphicsExtractor g, Tag t) {
        int id = t.p.id, rgb = 0xFF000000 | t.p.color;
        float open = Anim.to("wp.open." + id, t.at.wide ? 1f : 0f, 14f), look = Anim.to("wp.look." + id, t.aimed ? 1f : 0f, 10f);
        float dy = Anim.to("wp.dy." + id, t.at.dy, 14f);
        float x0 = t.at.small0 + (t.at.wide0 - t.at.small0) * open, x1 = t.at.small1 + (t.at.wide1 - t.at.small1) * open;
        float top = t.at.top + dy, k = t.size, w = (x1 - x0) / k;
        Draw.alpha = t.off ? 0.94f : (float) Math.max(0.72, 1 - t.dist / 2500) * (1 - look) + look;

        if (t.off) {
            // the arrow goes round the icon
            float cx = t.at.small0 + H * k / 2, cy = top + H * k / 2, out = 12.5f + (Anim.still() ? 0 : 0.8f * (float) Math.sin(System.currentTimeMillis() / 300.0));
            g.pose().pushMatrix();
            g.pose().translate(cx, cy);
            g.pose().rotate((float) Math.atan2(t.dy, t.dx));
            Draw.mark(g, "arrow", out, 0, 9, 0x59000000);
            Draw.mark(g, "arrow", out, 0, 7.5f, rgb);
            g.pose().popMatrix();
        } else {
            // the place itself, and the point of the label
            g.pose().pushMatrix();
            g.pose().translate(t.x, t.y);
            g.pose().scale(k, k);
            Draw.mark(g, "dot", 0, 0, 5.2f, 0x66000000);
            Draw.mark(g, "dot", 0, 0, 3.8f, 0xFFFFFFFF);
            Draw.mark(g, "dot", 0, 0, 2.6f, rgb);
            g.pose().popMatrix();
            if (Math.abs(dy) < 1f) Draw.mark(g, "tip", t.x, top + H * k + 2.9f * k, 6 * k, 0xC70A0E15);
        }

        g.pose().pushMatrix();
        g.pose().translate(x0, top);
        g.pose().scale(k, k);
        pill(g, "pill", -0.5f, 0.6f, w + 1, H + 0.6f, 0x2E000000);
        pill(g, "pill", 0, 0, w, H, GlassTheme.mix(0xC70A0E15, 0xE60A0E15, look));
        pill(g, "pill_rim", 0, 0, w, H, Anim.color(0.30f + 0.55f * look, GlassTheme.mix(rgb, 0xFFFFFFFF, 0.25f)));
        // the icon keeps its place at the edge of the screen: right end there, left end everywhere else
        boolean right = t.off && t.dx > 0.35f;
        float ix = right ? w - H / 2 : H / 2;
        Draw.mark(g, "dot", ix, H / 2, 12.4f, rgb);
        icon(g, t.p.icon, ix, H / 2, 8.2f, GlassTheme.luminance(rgb) > 0.62 ? 0xFF10141C : 0xFFFFFFFF);
        float words = Anim.clamp((open - 0.45f) / 0.55f);
        if (words > 0.02f) {
            float keep = Draw.alpha, tx = right ? 7 : H + 2;
            Draw.alpha = keep * words;
            Draw.text(g, t.p.name, tx, 4, 0xFFFFFFFF, false);
            g.pose().translate(tx + Draw.width(t.p.name) + 5, 4.7f);
            g.pose().scale(0.85f, 0.85f);
            Draw.text(g, t.far, 0, 0, GlassTheme.mix(rgb, 0xFFFFFFFF, 0.55f), false);
            Draw.alpha = keep;
        }
        g.pose().popMatrix();
    }

    private static void pill(GuiGraphicsExtractor g, String name, float x, float y, float w, float h, int argb) {
        int wi = Math.max(17, Math.round(w * 17 / h));
        g.pose().pushMatrix();
        g.pose().translate(x, y);
        g.pose().scale(w / wi, h / 17f);
        Draw.sprite(g, Identifier.fromNamespaceAndPath("xenion-client", "glass/" + name), 0, 0, wi, 17, argb);
        g.pose().popMatrix();
    }

    private static void icon(GuiGraphicsExtractor g, String name, float x, float y, float size, int argb) {
        int i = Math.max(0, Waypoints.ICONS.indexOf(name));
        g.pose().pushMatrix();
        g.pose().translate(x - size / 2, y - size / 2);
        g.pose().scale(size / 16f, size / 16f);
        g.blit(Compat.TEXTURED, SHEET, 0, 0, (float) (i * PX), 0f, 16, 16, PX, PX, Waypoints.ICONS.size() * PX, PX, Draw.c(argb));
        g.pose().popMatrix();
    }

    private static String distance(double d) {
        return d >= 1000 ? String.format(Locale.US, "%.1f km", d / 1000) : Math.round(d) + " m";
    }

    /** Finds the points on the screen, with the camera the world was drawn with. */
    private static final class View {
        final double cx, cy, cz, tanX, tanY;
        final Vector3fc f, u, l;
        final int w, h;

        View(Camera cam, double fovDeg, int w, int h) {
            Vec3 p = cam.position();
            cx = p.x; cy = p.y; cz = p.z;
            f = cam.forwardVector(); u = cam.upVector(); l = cam.leftVector();
            this.w = w; this.h = h;
            tanY = Math.tan(Math.toRadians(fovDeg) / 2);
            tanX = tanY * w / (double) Math.max(1, h);
        }

        /** Puts the label where the place is, or at the edge. False: nothing to draw. */
        boolean aim(Tag t, double px, double py, double pz, boolean arrows) {
            double x = px - cx, y = py - cy, z = pz - cz;
            double side = -(x * l.x() + y * l.y() + z * l.z()) / tanX, up = (x * u.x() + y * u.y() + z * u.z()) / tanY, ahead = x * f.x() + y * f.y() + z * f.z();
            if (ahead > 0.05) {
                float sx = (float) ((side / ahead + 1) / 2 * w), sy = (float) ((1 - up / ahead) / 2 * h);
                if (sx >= EDGE && sx <= w - EDGE && sy >= EDGE + H && sy <= h - 12) {
                    t.x = sx; t.y = sy;
                    t.aimed = Math.hypot(sx - w / 2.0, sy - h / 2.0) < 34;
                    t.size = (float) Math.max(0.84, 1.0 - t.dist / 1200.0) + 0.1f * Anim.to("wp.look." + t.p.id, t.aimed ? 1f : 0f, 0f);
                    return true;
                }
            }
            if (!arrows || t.dist < 4) return false; // no arrow to where you stand
            double dx = side * w, dy = -up * h;
            if (ahead < 0 && Math.abs(dx) < 1e-3 && Math.abs(dy) < 1e-3) dy = 1; // right behind you
            double len = Math.hypot(dx, dy);
            if (len < 1e-6) return false;
            dx /= len; dy /= len;
            double hw = w / 2.0 - EDGE, hh = dy > 0 ? h / 2.0 - BOTTOM : h / 2.0 - EDGE;
            double k = Math.min(Math.abs(dx) > 1e-6 ? hw / Math.abs(dx) : Double.MAX_VALUE, Math.abs(dy) > 1e-6 ? hh / Math.abs(dy) : Double.MAX_VALUE);
            t.off = true; t.dx = (float) dx; t.dy = (float) dy; t.size = 1f;
            t.x = (float) (w / 2.0 + dx * k); t.y = (float) (h / 2.0 + dy * k);
            return true;
        }
    }
}
