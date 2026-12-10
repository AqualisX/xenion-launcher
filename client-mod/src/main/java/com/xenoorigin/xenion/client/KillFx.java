package com.xenoorigin.xenion.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.particles.DustParticleOptions;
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
import java.util.Set;

/**
 * Kill effects: particles and a sound where something you hit dies (within 3 seconds of your hit).
 * Drawn only on your screen; nothing is sent to the server. Free designs always work; the others
 * only once owned (the store isn't selling yet, so for now that's never).
 */
public final class KillFx {
    public static final Set<String> FREE = Set.of("splash", "sparkle", "hearts");
    public static final Set<String> PAID = Set.of("lightning", "tide", "aurora", "frost", "ember", "starfall");

    private record Run(String id, double x, double y, double z, float h, long start) {}

    private static final List<Run> running = new ArrayList<>();
    private static int target = -1;
    private static long hitAt, lastStep;

    private KillFx() {}

    /** The effect to play, or null for none / not allowed. */
    static String chosen() {
        if (!AqualisConfig.on("kill_effect")) return null;
        String id = AqualisConfig.str("kill_effect_style", "splash");
        if (FREE.contains(id)) return id;
        if (PAID.contains(id) && owned(id)) return id;
        return null;
    }

    private static boolean owned(String id) {
        for (String s : AqualisConfig.str("kill_owned", "").split(",")) if (s.trim().equals(id)) return true;
        return false;
    }

    /** You attacked this entity (see MultiPlayerGameModeMixin). */
    public static void hit(Entity e) {
        if (e instanceof LivingEntity) { target = e.getId(); hitAt = System.currentTimeMillis(); }
    }

    /** Every frame: notice the kill, and keep running effects going in 50 ms steps. */
    public static void tick() {
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (level == null) { running.clear(); target = -1; return; }
        long now = System.currentTimeMillis();
        if (target >= 0) {
            if (now - hitAt > 3000) target = -1;
            else {
                Entity e = level.getEntity(target);
                if (e instanceof LivingEntity le && le.isDeadOrDying()) {
                    String id = chosen();
                    if (id != null) start(id, le);
                    target = -1;
                }
            }
        }
        if (running.isEmpty()) return;
        if (now - lastStep < 50) return;
        lastStep = now;
        for (Iterator<Run> it = running.iterator(); it.hasNext(); ) {
            Run r = it.next();
            float t = (now - r.start) / 1000f;
            if (t > 1.6f) { it.remove(); continue; }
            step(level, r, t);
        }
    }

    /** Plays an effect where you stand (the launcher's "Try it" in single player). */
    public static void preview(String id) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || !(FREE.contains(id) || PAID.contains(id))) return;
        double a = Math.toRadians(mc.player.getYRot());
        running.add(new Run(id, mc.player.getX() - Math.sin(a) * 3, mc.player.getY(), mc.player.getZ() + Math.cos(a) * 3, 1.8f, System.currentTimeMillis()));
        sound(mc.level, running.get(running.size() - 1));
    }

    private static void start(String id, LivingEntity e) {
        if (running.size() > 8) running.remove(0);
        Run r = new Run(id, e.getX(), e.getY(), e.getZ(), e.getBbHeight(), System.currentTimeMillis());
        running.add(r);
        sound(Minecraft.getInstance().level, r);
    }

    private static void sound(ClientLevel l, Run r) {
        if (l == null) return;
        switch (r.id) {
            case "splash": play(l, r, SoundEvents.PLAYER_SPLASH, 0.6f, 1.2f); play(l, r, SoundEvents.BUBBLE_POP, 1f, 1f); break;
            case "sparkle": play(l, r, SoundEvents.AMETHYST_BLOCK_CHIME, 1f, 1.4f); break;
            case "hearts": play(l, r, SoundEvents.NOTE_BLOCK_CHIME.value(), 0.8f, 1.6f); break;
            case "lightning": play(l, r, SoundEvents.LIGHTNING_BOLT_THUNDER, 0.35f, 1.6f); break;
            case "tide": play(l, r, SoundEvents.PLAYER_SPLASH, 0.9f, 0.8f); play(l, r, SoundEvents.BUBBLE_COLUMN_BUBBLE_POP, 1f, 1f); break;
            case "aurora": play(l, r, SoundEvents.BEACON_ACTIVATE, 0.5f, 1.8f); break;
            case "frost": play(l, r, SoundEvents.GLASS_BREAK, 0.7f, 1.3f); play(l, r, SoundEvents.POWDER_SNOW_BREAK, 1f, 1f); break;
            case "ember": play(l, r, SoundEvents.FIRECHARGE_USE, 0.6f, 1.3f); play(l, r, SoundEvents.LAVA_POP, 1f, 1f); break;
            case "starfall": play(l, r, SoundEvents.FIREWORK_ROCKET_TWINKLE, 0.8f, 1.2f); break;
            default: break;
        }
    }

    private static void play(ClientLevel l, Run r, SoundEvent s, float vol, float pitch) {
        l.playLocalSound(r.x, r.y + r.h / 2, r.z, s, SoundSource.PLAYERS, vol, pitch, false);
    }

    private static void step(ClientLevel l, Run r, float t) {
        java.util.Random rnd = new java.util.Random();
        double cx = r.x, cy = r.y, cz = r.z;
        float h = Math.max(0.6f, r.h);
        switch (r.id) {
            case "splash":
                if (t < 0.3f) for (int i = 0; i < 14; i++) {
                    double a = rnd.nextDouble() * Math.PI * 2;
                    add(l, ParticleTypes.SPLASH, cx + Math.cos(a) * 0.4, cy + h * 0.5, cz + Math.sin(a) * 0.4, Math.cos(a) * 0.2, 0.35, Math.sin(a) * 0.2);
                    add(l, ParticleTypes.BUBBLE_POP, cx + rnd.nextGaussian() * 0.3, cy + rnd.nextDouble() * h, cz + rnd.nextGaussian() * 0.3, 0, 0.05, 0);
                }
                break;
            case "sparkle":
                if (t < 0.6f) for (int i = 0; i < 6; i++) {
                    double a = rnd.nextDouble() * Math.PI * 2, u = rnd.nextDouble() * 2 - 1;
                    double s = Math.sqrt(1 - u * u) * 0.18;
                    add(l, ParticleTypes.END_ROD, cx, cy + h * 0.6, cz, Math.cos(a) * s, u * 0.18, Math.sin(a) * s);
                }
                break;
            case "hearts":
                if (t < 0.5f) for (int i = 0; i < 3; i++)
                    add(l, ParticleTypes.HEART, cx + rnd.nextGaussian() * 0.35, cy + h * (0.4 + t), cz + rnd.nextGaussian() * 0.35, 0, 0.1, 0);
                break;
            case "lightning":
                if (t < 0.25f) for (int i = 0; i < 24; i++) {
                    double y = cy + rnd.nextDouble() * 6;
                    add(l, ParticleTypes.ELECTRIC_SPARK, cx + rnd.nextGaussian() * 0.12, y, cz + rnd.nextGaussian() * 0.12, rnd.nextGaussian() * 0.1, -0.2, rnd.nextGaussian() * 0.1);
                }
                if (t > 0.1f && t < 0.5f) for (int i = 0; i < 6; i++)
                    add(l, ParticleTypes.GLOW, cx + rnd.nextGaussian() * 0.5, cy + 0.1, cz + rnd.nextGaussian() * 0.5, 0, 0.05, 0);
                break;
            case "tide": {
                float ring = Math.min(1f, t / 0.8f) * 2.2f;
                for (int i = 0; i < 16; i++) {
                    double a = i * Math.PI / 8 + t * 4;
                    add(l, ParticleTypes.SPLASH, cx + Math.cos(a) * ring, cy + 0.2 + Math.sin(t * 6) * 0.2, cz + Math.sin(a) * ring, 0, 0.15, 0);
                }
                if (t < 0.8f) for (int i = 0; i < 4; i++)
                    add(l, ParticleTypes.BUBBLE_COLUMN_UP, cx + rnd.nextGaussian() * 0.3, cy + rnd.nextDouble() * h, cz + rnd.nextGaussian() * 0.3, 0, 0.2, 0);
                break;
            }
            case "aurora": {
                int[] colors = {0x5AE0C8, 0x6FA8FF, 0xB07CFF, 0x52F2A0};
                for (int i = 0; i < 4; i++) {
                    double a = t * 7 + i * Math.PI / 2;
                    double y = cy + t * 1.6 * h;
                    add(l, new DustParticleOptions(colors[i], 1.4f), cx + Math.cos(a) * 0.7, y, cz + Math.sin(a) * 0.7, 0, 0.02, 0);
                }
                break;
            }
            case "frost":
                if (t < 0.4f) for (int i = 0; i < 10; i++) {
                    double a = rnd.nextDouble() * Math.PI * 2;
                    add(l, ParticleTypes.SNOWFLAKE, cx, cy + h * 0.5, cz, Math.cos(a) * 0.25, rnd.nextDouble() * 0.2, Math.sin(a) * 0.25);
                }
                break;
            case "ember":
                if (t < 0.5f) for (int i = 0; i < 6; i++) {
                    add(l, ParticleTypes.FLAME, cx + rnd.nextGaussian() * 0.3, cy + rnd.nextDouble() * h, cz + rnd.nextGaussian() * 0.3, 0, 0.06, 0);
                    if (i % 3 == 0) add(l, ParticleTypes.LAVA, cx, cy + h * 0.5, cz, 0, 0, 0);
                }
                break;
            case "starfall":
                if (t < 1.0f) for (int i = 0; i < 5; i++)
                    add(l, ParticleTypes.FIREWORK, cx + rnd.nextGaussian() * 1.2, cy + 4 - t * 2, cz + rnd.nextGaussian() * 1.2, 0, -0.25, 0);
                break;
            default: break;
        }
    }

    private static void add(ClientLevel l, ParticleOptions p, double x, double y, double z, double vx, double vy, double vz) {
        l.addParticle(p, x, y, z, vx, vy, vz);
    }
}
