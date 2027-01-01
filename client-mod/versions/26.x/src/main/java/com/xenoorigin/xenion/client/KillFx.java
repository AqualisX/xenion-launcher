package com.xenoorigin.xenion.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Kill animations. When something you hit dies (within 3 seconds of your hit) it plays a death
 * animation instead of just tipping over: it rises away, shatters, spins away, gets launched,
 * sinks, burns up, freezes and breaks, is struck by lightning or floats off in hearts. On your
 * screen a hit marker flashes when you land a hit, and a kill pop with your streak shows on a kill.
 * All of it is drawn only on your screen; nothing is sent to the server. Every style is free.
 */
public final class KillFx {
    public static final List<String> STYLES = List.of("soar", "shatter", "spin", "launch", "sink", "burn", "freeze", "strike", "hearts", "classic");
    /** How long the body animation takes (the game removes the body after 1 second). */
    static final float LENGTH = 0.95f;

    private record Run(String id, double x, double y, double z, float h, long start) {}
    private record Death(String style, long start) {}

    private static final List<Run> running = new ArrayList<>();
    private static final Map<Integer, Death> deaths = new ConcurrentHashMap<>();
    private static final Random rnd = new Random();
    private static int target = -1;
    private static long hitAt, lastStep;
    // on screen
    private static long markAt, popAt, lastKillAt;
    private static boolean markKill;
    private static int streak;
    private static String popName = "";

    private KillFx() {}

    /** A saved style; anything else (like the effect names from 1.9) is the first one, as in the launcher. */
    static String style(String saved) { return STYLES.contains(saved) ? saved : "soar"; }

    /** The animation to play, or null when kill animations are off. */
    static String chosen() {
        if (!AqualisConfig.on("kill_effect")) return null;
        return style(AqualisConfig.str("kill_effect_style", "soar"));
    }

    /** "all" (marker and kill pop), "marker" or "off". */
    static String hud() { return AqualisConfig.str("kill_hud", "all"); }

    /** You attacked this entity (see MultiPlayerGameModeMixin). */
    public static void hit(Entity e) {
        if (!(e instanceof LivingEntity le) || le.isDeadOrDying()) return;
        target = e.getId();
        hitAt = System.currentTimeMillis();
        if (AqualisConfig.on("kill_effect") && !hud().equals("off")) { markAt = hitAt; markKill = false; }
    }

    /** Every frame: notice the kill, and keep running particles going in 50 ms steps. */
    public static void tick() {
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (level == null) { running.clear(); deaths.clear(); target = -1; return; }
        long now = System.currentTimeMillis();
        if (target >= 0) {
            if (now - hitAt > 3000) target = -1;
            else {
                Entity e = level.getEntity(target);
                if (e instanceof LivingEntity le && le.isDeadOrDying()) {
                    String id = chosen();
                    if (id != null) killed(le, id, now);
                    target = -1;
                }
            }
        }
        if (!deaths.isEmpty()) deaths.values().removeIf(d -> now - d.start > 2000);
        if (running.isEmpty() || now - lastStep < 50) return;
        lastStep = now;
        for (Iterator<Run> it = running.iterator(); it.hasNext(); ) {
            Run r = it.next();
            float t = (now - r.start) / 1000f;
            if (t > 1.4f) { it.remove(); continue; }
            step(level, r, t);
        }
    }

    private static void killed(LivingEntity e, String id, long now) {
        if (!id.equals("classic")) deaths.put(e.getId(), new Death(id, now));
        if (deaths.size() > 64) deaths.clear();
        if (running.size() > 8) running.remove(0);
        Run r = new Run(id, e.getX(), e.getY(), e.getZ(), e.getBbHeight(), now);
        running.add(r);
        sound(Minecraft.getInstance().level, r);
        // on screen
        if (!hud().equals("off")) { markAt = now; markKill = true; }
        streak = now - lastKillAt < 5000 ? streak + 1 : 1;
        lastKillAt = now;
        popAt = now;
        popName = e.getDisplayName() == null ? "" : e.getDisplayName().getString();
        if (popName.length() > 20) popName = popName.substring(0, 19) + "…";
    }

    /** Plays an animation's particles and sound where you look (the launcher's "Try it"). */
    public static void preview(String id) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;
        id = style(id);
        double a = Math.toRadians(mc.player.getYRot());
        running.add(new Run(id, mc.player.getX() - Math.sin(a) * 3, mc.player.getY(), mc.player.getZ() + Math.cos(a) * 3, 1.8f, System.currentTimeMillis()));
        sound(mc.level, running.get(running.size() - 1));
        long now = System.currentTimeMillis();
        markAt = now; markKill = true; popAt = now; popName = "Preview"; streak = 1;
    }

    // ---- the body: called while the game builds and draws the dying entity ----

    /** While the render state is built: if this entity is one you killed, take over its death. */
    public static void extract(LivingEntity e, LivingEntityRenderState state) {
        if (!(state instanceof KillState ks)) return;
        Death d = deaths.isEmpty() ? null : deaths.get(e.getId());
        if (d == null || !e.isDeadOrDying()) { ks.aqualis$set(null, -1f); return; }
        ks.aqualis$set(d.style, (System.currentTimeMillis() - d.start) / 1000f);
        if (!d.style.equals("strike")) state.deathTime = 0f; // no tipping over: the animation does the work
        state.hasRedOverlay = false;
    }

    /** After the game turned the body: move, spin and scale it for the animation. */
    public static void transform(LivingEntityRenderState state, PoseStack pose) {
        if (!(state instanceof KillState ks) || ks.aqualis$style() == null) return;
        float t = ks.aqualis$time(), x = Math.min(1f, t / LENGTH);
        float h = state.boundingBoxHeight / Math.max(0.01f, state.scale);
        float mid = h / 2f;
        switch (ks.aqualis$style()) {
            case "soar": { // rises, turning, and fades to a point
                pose.translate(0f, 1.3f * easeOut(x), 0f);
                Compat.rotate(pose, Axis.YP.rotationDegrees(360f * easeIn(x)));
                scaleAt(pose, mid, 1f - easeIn(x), 1f - easeIn(x));
                break;
            }
            case "shatter": { // squashes like it's hit hard, then breaks apart
                float squash = spring(t, 0.18f);
                if (t > 0.42f) { scaleAt(pose, mid, 0.001f, 0.001f); break; }
                scaleAt(pose, 0f, 1f + 0.3f * squash, 1f - 0.35f * squash);
                pose.translate(jitter(0.03f * squash), 0f, jitter(0.03f * squash));
                break;
            }
            case "spin": { // spins faster and faster into nothing
                Compat.rotate(pose, Axis.YP.rotationDegrees(1080f * x * x));
                pose.translate(0f, 0.3f * x, 0f);
                float s = 1f - easeIn(x);
                scaleAt(pose, mid, s, s);
                break;
            }
            case "launch": { // knocked up and away, tumbling
                float up = 2.6f * x - 2.2f * x * x;
                pose.translate(0f, up + 0.2f * x, 2.4f * x);
                pose.translate(0f, mid, 0f);
                Compat.rotate(pose, Axis.XP.rotationDegrees(540f * easeOut(x)));
                pose.translate(0f, -mid, 0f);
                if (x > 0.8f) scaleAt(pose, mid, (1f - x) / 0.2f, (1f - x) / 0.2f);
                break;
            }
            case "sink": { // wobbles and sinks into the ground
                pose.translate(0f, -h * 1.05f * easeIn(x), 0f);
                Compat.rotate(pose, Axis.ZP.rotationDegrees(8f * (float) Math.sin(t * 18f) * (1f - x)));
                break;
            }
            case "burn": { // shakes and shrinks down into the floor
                pose.translate(jitter(0.04f * (1f - x)), 0f, jitter(0.04f * (1f - x)));
                scaleAt(pose, 0f, 1f - 0.4f * x, 1f - easeIn(x));
                break;
            }
            case "freeze": { // stops dead, shivers, then breaks
                if (t > 0.62f) { scaleAt(pose, mid, 0.001f, 0.001f); break; }
                float shiver = t > 0.35f ? (t - 0.35f) / 0.27f : 0f;
                pose.translate(jitter(0.025f * shiver), 0f, jitter(0.025f * shiver));
                scaleAt(pose, mid, 1.04f, 1.04f);
                break;
            }
            case "strike": { // jolts, then falls over (the game's own fall)
                if (t < 0.18f) pose.translate(jitter(0.06f), jitter(0.04f), jitter(0.06f));
                break;
            }
            case "hearts": { // floats gently up and away
                pose.translate(0f, 1.1f * easeOut(x), 0f);
                Compat.rotate(pose, Axis.ZP.rotationDegrees(6f * (float) Math.sin(t * 6f)));
                scaleAt(pose, mid, 1f - easeIn(x), 1f - easeIn(x));
                break;
            }
            default: break;
        }
    }

    /** Scales around a height: [xz] sideways, [y] up and down. */
    private static void scaleAt(PoseStack pose, float at, float xz, float y) {
        xz = Math.max(0.001f, xz); y = Math.max(0.001f, y);
        pose.translate(0f, at, 0f);
        pose.scale(xz, y, xz);
        pose.translate(0f, -at, 0f);
    }

    private static float jitter(float a) { return (rnd.nextFloat() * 2f - 1f) * a; }

    // ---- on screen ----

    /** The hit marker around the crosshair and the kill pop under it. */
    public static void renderHud(GuiGraphicsExtractor g) {
        long now = System.currentTimeMillis();
        String mode = hud();
        if (mode.equals("off") || !AqualisConfig.on("kill_effect")) return;
        Minecraft mc = Minecraft.getInstance();
        if (Compat.hudHidden(mc) || mc.player == null) return;
        int cx = g.guiWidth() / 2, cy = g.guiHeight() / 2;
        float mt = (now - markAt) / 1000f;
        float mLen = markKill ? 0.45f : 0.22f;
        if (markAt > 0 && mt >= 0f && mt < mLen) {
            float a = 1f - mt / mLen;
            float gap = 5f + (markKill ? 4f : 2f) * spring(mt, 0.12f), arm = markKill ? 6.5f : 5f;
            int col = argb(a, markKill ? 0xFF4C9BFF : 0xFFFFFFFF);
            for (int i = 0; i < 4; i++) {
                g.pose().pushMatrix();
                g.pose().translate(cx + 0.5f, cy + 0.5f);
                g.pose().rotate((float) (Math.PI / 4 + i * Math.PI / 2));
                Draw.bar(g, gap - 0.4f, -1.1f, arm + 0.8f, 2.2f, argb(a * 0.45f, 0xFF000000));
                Draw.bar(g, gap, -0.7f, arm, 1.4f, col);
                g.pose().popMatrix();
            }
        }
        if (!mode.equals("all")) return;
        float pt = (now - popAt) / 1000f;
        if (popAt == 0 || pt < 0f || pt > 2.2f) return;
        float alpha = pt < 1.8f ? 1f : 1f - (pt - 1.8f) / 0.4f;
        float s = 0.75f + 0.25f * spring(pt, 0.22f);
        Font font = mc.font;
        String label = streak >= 2 ? "KILL  ×" + streak : "KILL";
        int lw = font.width(label), nw = font.width(popName);
        int w = Math.max(lw, nw);
        float y = cy + 20 - 4f * Math.max(0f, pt - 1.8f) / 0.4f;
        g.pose().pushMatrix();
        g.pose().translate(cx, y);
        g.pose().scale(s, s);
        // a thin line that grows from the centre, then the label and the name
        float lineW = (w / 2f + 6) * easeOut(pt / 0.3f);
        Draw.bar(g, -lineW, 0, 2 * lineW, 1f, argb(alpha * 0.6f, 0xFFFFFFFF));
        Draw.text(g, label, -lw / 2f, 4, argb(alpha, 0xFF4C9BFF), true);
        if (!popName.isEmpty()) Draw.text(g, popName, -nw / 2f, 15, argb(alpha * 0.9f, 0xFFF2F3F5), true);
        g.pose().popMatrix();
    }

    private static int argb(float a, int rgb) {
        int al = Math.max(0, Math.min(255, Math.round(a * ((rgb >>> 24) & 0xFF))));
        return (al << 24) | (rgb & 0xFFFFFF);
    }

    // ---- particles and sounds ----

    private static void sound(ClientLevel l, Run r) {
        if (l == null) return;
        switch (r.id) {
            case "soar": play(l, r, SoundEvents.AMETHYST_BLOCK_CHIME, 1f, 1.4f); play(l, r, SoundEvents.BEACON_DEACTIVATE, 0.3f, 2f); break;
            case "shatter": play(l, r, Compat.glassBreak(), 0.7f, 1.1f); break;
            case "spin": play(l, r, SoundEvents.FIREWORK_ROCKET_TWINKLE, 0.7f, 1.3f); break;
            case "launch": play(l, r, SoundEvents.FIREWORK_ROCKET_LAUNCH, 0.8f, 1.1f); break;
            case "sink": play(l, r, SoundEvents.PLAYER_SPLASH, 0.8f, 0.8f); play(l, r, SoundEvents.BUBBLE_COLUMN_BUBBLE_POP, 1f, 1f); break;
            case "burn": play(l, r, SoundEvents.FIRECHARGE_USE, 0.6f, 1.3f); play(l, r, SoundEvents.LAVA_POP, 1f, 1f); break;
            case "freeze": play(l, r, Compat.snowBreak(), 1f, 0.9f); break;
            case "strike": play(l, r, SoundEvents.LIGHTNING_BOLT_THUNDER, 0.3f, 1.7f); break;
            case "hearts": play(l, r, SoundEvents.NOTE_BLOCK_CHIME.value(), 0.8f, 1.6f); break;
            default: play(l, r, SoundEvents.EXPERIENCE_ORB_PICKUP, 0.5f, 1.4f); break;
        }
    }

    private static void play(ClientLevel l, Run r, SoundEvent s, float vol, float pitch) {
        l.playLocalSound(r.x, r.y + r.h / 2, r.z, s, SoundSource.PLAYERS, vol, pitch, false);
    }

    private static void step(ClientLevel l, Run r, float t) {
        double cx = r.x, cy = r.y, cz = r.z;
        float h = Math.max(0.6f, r.h);
        float x = Math.min(1f, t / LENGTH);
        switch (r.id) {
            case "soar":
                if (t < LENGTH) for (int i = 0; i < 3; i++)
                    add(l, ParticleTypes.END_ROD, cx + rnd.nextGaussian() * 0.25, cy + 1.3 * easeOut(x) + rnd.nextDouble() * h, cz + rnd.nextGaussian() * 0.25, 0, 0.04, 0);
                break;
            case "shatter":
                if (t > 0.4f && t < 0.5f) for (int i = 0; i < 24; i++) {
                    double a = rnd.nextDouble() * Math.PI * 2, u = rnd.nextDouble() * 2 - 1, sp = 0.25 + rnd.nextDouble() * 0.15;
                    double q = Math.sqrt(1 - u * u);
                    add(l, ParticleTypes.CRIT, cx, cy + h * 0.5, cz, Math.cos(a) * q * sp, u * sp + 0.1, Math.sin(a) * q * sp);
                    if (i % 3 == 0) add(l, ParticleTypes.POOF, cx + rnd.nextGaussian() * 0.2, cy + rnd.nextDouble() * h, cz + rnd.nextGaussian() * 0.2, 0, 0.02, 0);
                }
                break;
            case "spin":
                if (t < LENGTH) for (int i = 0; i < 3; i++) {
                    double a = t * 20 + i * Math.PI * 2 / 3, rr = 0.6 * (1 - x);
                    add(l, ParticleTypes.ELECTRIC_SPARK, cx + Math.cos(a) * rr, cy + 0.3 * x + h * 0.5, cz + Math.sin(a) * rr, 0, 0.02, 0);
                }
                if (t > LENGTH - 0.05f && t < LENGTH + 0.05f) for (int i = 0; i < 16; i++)
                    add(l, ParticleTypes.END_ROD, cx, cy + h * 0.5 + 0.3, cz, rnd.nextGaussian() * 0.15, rnd.nextGaussian() * 0.15, rnd.nextGaussian() * 0.15);
                break;
            case "launch":
                if (t < 0.1f) for (int i = 0; i < 8; i++) add(l, ParticleTypes.POOF, cx + rnd.nextGaussian() * 0.3, cy + 0.1, cz + rnd.nextGaussian() * 0.3, 0, 0.05, 0);
                break;
            case "sink": {
                float ring = Math.min(1f, t / 0.7f) * 1.4f;
                if (t < 1f) for (int i = 0; i < 12; i++) {
                    double a = i * Math.PI / 6 + t * 3;
                    add(l, ParticleTypes.SPLASH, cx + Math.cos(a) * ring, cy + 0.1, cz + Math.sin(a) * ring, 0, 0.12, 0);
                }
                if (t < 0.8f) for (int i = 0; i < 3; i++)
                    add(l, ParticleTypes.BUBBLE_POP, cx + rnd.nextGaussian() * 0.3, cy + rnd.nextDouble() * 0.4, cz + rnd.nextGaussian() * 0.3, 0, 0.05, 0);
                break;
            }
            case "burn":
                if (t < LENGTH) for (int i = 0; i < 4; i++) {
                    add(l, ParticleTypes.FLAME, cx + rnd.nextGaussian() * 0.3, cy + rnd.nextDouble() * h * (1 - x), cz + rnd.nextGaussian() * 0.3, 0, 0.04, 0);
                    if (i == 0) add(l, ParticleTypes.SMOKE, cx + rnd.nextGaussian() * 0.2, cy + h * (1 - x), cz + rnd.nextGaussian() * 0.2, 0, 0.05, 0);
                }
                if (t > LENGTH - 0.06f && t < LENGTH + 0.06f) add(l, ParticleTypes.LAVA, cx, cy + 0.2, cz, 0, 0, 0);
                break;
            case "freeze":
                if (t < 0.6f) for (int i = 0; i < 2; i++)
                    add(l, ParticleTypes.SNOWFLAKE, cx + rnd.nextGaussian() * 0.4, cy + rnd.nextDouble() * h, cz + rnd.nextGaussian() * 0.4, 0, -0.02, 0);
                if (t > 0.6f && t < 0.7f) for (int i = 0; i < 24; i++) {
                    double a = rnd.nextDouble() * Math.PI * 2;
                    add(l, ParticleTypes.SNOWFLAKE, cx, cy + rnd.nextDouble() * h, cz, Math.cos(a) * 0.22, rnd.nextDouble() * 0.15, Math.sin(a) * 0.22);
                }
                break;
            case "strike":
                if (t < 0.2f) for (int i = 0; i < 20; i++)
                    add(l, ParticleTypes.ELECTRIC_SPARK, cx + rnd.nextGaussian() * 0.12, cy + rnd.nextDouble() * 6, cz + rnd.nextGaussian() * 0.12, rnd.nextGaussian() * 0.1, -0.2, rnd.nextGaussian() * 0.1);
                if (t > 0.1f && t < 0.5f) for (int i = 0; i < 4; i++)
                    add(l, ParticleTypes.GLOW, cx + rnd.nextGaussian() * 0.5, cy + 0.1, cz + rnd.nextGaussian() * 0.5, 0, 0.05, 0);
                break;
            case "hearts":
                if (t < 0.7f) for (int i = 0; i < 2; i++)
                    add(l, ParticleTypes.HEART, cx + rnd.nextGaussian() * 0.35, cy + 1.1 * easeOut(x) + h * (0.3 + rnd.nextDouble() * 0.6), cz + rnd.nextGaussian() * 0.35, 0, 0.1, 0);
                break;
            default:
                if (t < 0.2f) for (int i = 0; i < 6; i++)
                    add(l, ParticleTypes.POOF, cx + rnd.nextGaussian() * 0.3, cy + rnd.nextDouble() * h, cz + rnd.nextGaussian() * 0.3, 0, 0.03, 0);
                break;
        }
    }

    private static void add(ClientLevel l, ParticleOptions p, double x, double y, double z, double vx, double vy, double vz) {
        l.addParticle(p, x, y, z, vx, vy, vz);
    }

    // ---- curves ----

    static float easeIn(float x) { x = Math.max(0f, Math.min(1f, x)); return x * x * x; }

    static float easeOut(float x) { x = Math.max(0f, Math.min(1f, x)); float u = 1f - x; return 1f - u * u * u; }

    /** 0 → 1 over about [time] seconds, a little past 1 and back (a damped spring). */
    static float spring(float t, float time) {
        if (t <= 0f) return 0f;
        float x = t / time;
        return 1f - (float) (Math.exp(-4.2f * x) * Math.cos(5.2f * x));
    }
}
