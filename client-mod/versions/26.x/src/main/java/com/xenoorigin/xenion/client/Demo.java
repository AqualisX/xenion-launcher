package com.xenoorigin.xenion.client;

import com.xenoorigin.xenion.client.mixin.MouseHandlerAccessor;
import net.minecraft.client.CameraType;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.phys.EntityHitResult;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * Development only: plays a script that drives the game, to record the short clips shown for each
 * mod in the launcher. Does nothing unless the game is started with -Daqualis.demo=&lt;script file&gt;,
 * which the launcher never does.
 */
public final class Demo {
    private static final String SCRIPT = System.getProperty("aqualis.demo");
    private static List<String> lines;
    private static int pc, waitTicks;
    private static float turnYaw, turnPitch, fYaw, fPitch;
    private static int turnLeft, fLeft;

    private Demo() {}

    // ---- FPS bench (development only): every frame's time between bench start and stop ----
    private static String benchName;
    private static long benchLast;
    private static long[] benchFrames = new long[1 << 16];
    private static int benchCount;

    private static void benchStart(String name) { benchName = name; benchCount = 0; benchLast = 0; }

    /** Called at the start of every frame (GameRenderer.render). */
    public static void frame() {
        if (benchName == null) return;
        long now = System.nanoTime();
        if (benchLast != 0 && benchCount < benchFrames.length) benchFrames[benchCount++] = now - benchLast;
        benchLast = now;
    }

    private static void benchStop() {
        if (benchName == null) return;
        String dir = System.getProperty("aqualis.bench", ".");
        StringBuilder sb = new StringBuilder();
        double total = 0;
        for (int i = 0; i < benchCount; i++) { sb.append(benchFrames[i] / 1000).append('\n'); total += benchFrames[i]; }
        try { Files.writeString(Path.of(dir, benchName + ".frames"), sb.toString()); } catch (Exception ignored) { }
        System.out.println("[AQBENCH] " + benchName + " frames=" + benchCount + " avgfps=" + String.format("%.1f", benchCount / (total / 1e9)));
        System.out.flush();
        benchName = null;
    }

    /** True while a demo script runs: quiets the on-screen notes some settings show when switched. */
    public static boolean active() { return SCRIPT != null; }

    public static void tick() {
        if (SCRIPT == null) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null) return;
        Compat.toasts(mc).clear(); // no advancement or recipe pop-ups in the clips
        if (lines == null) {
            try { lines = new ArrayList<>(Files.readAllLines(Path.of(SCRIPT))); } catch (Exception e) { lines = List.of(); }
            waitTicks = 60;
        }
        if (turnLeft > 0) {
            turnLeft--;
            mc.player.setYRot(mc.player.getYRot() + turnYaw);
            mc.player.setXRot(mc.player.getXRot() + turnPitch);
        }
        if (fLeft > 0) { fLeft--; Freelook.yaw += fYaw; Freelook.pitch += fPitch; }
        if (waitTicks > 0) { waitTicks--; return; }
        while (pc < lines.size() && waitTicks == 0) run(mc, lines.get(pc++).trim());
    }

    private static void run(Minecraft mc, String line) {
        if (line.isEmpty() || line.startsWith("#")) return;
        String[] w = line.split(" ");
        String rest = line.contains(" ") ? line.substring(line.indexOf(' ') + 1) : "";
        try {
            switch (w[0]) {
                case "wait": waitTicks = Integer.parseInt(w[1]); break;
                case "cmd": mc.player.connection.sendCommand(rest); break;
                case "say": mc.player.connection.sendChat(rest); break;
                case "set": AqualisConfig.set(w[1], w[2]);
                    // the moment a mod is switched, so the launcher can show Off / On over its clip
                    if (w[2].equals("1")) System.out.println("[AQDEMO] on " + w[1] + " " + System.currentTimeMillis());
                    break;
                case "link": CommandLink.handle(AqualisConfig.token + " " + rest); break;
                case "rec": case "stop": System.out.println("[AQDEMO] " + line); System.out.flush(); break;
                case "look": mc.player.setYRot(Float.parseFloat(w[1])); mc.player.setXRot(Float.parseFloat(w[2]));
                    mc.player.yRotO = mc.player.getYRot(); mc.player.xRotO = mc.player.getXRot(); break;
                case "turn": turnLeft = Integer.parseInt(w[3]); turnYaw = Float.parseFloat(w[1]) / turnLeft; turnPitch = Float.parseFloat(w[2]) / turnLeft; break;
                case "fturn": fLeft = Integer.parseInt(w[3]); fYaw = Float.parseFloat(w[1]) / fLeft; fPitch = Float.parseFloat(w[2]) / fLeft; break;
                case "key": key(mc, w[1]).setDown(w[2].equals("down")); break;
                case "attack":
                    if (mc.hitResult instanceof EntityHitResult e) mc.gameMode.attack(mc.player, e.getEntity());
                    Compat.swing(mc.player); break;
                case "slot": mc.player.getInventory().setSelectedSlot(Integer.parseInt(w[1])); break;
                case "camera": mc.options.setCameraType(w[1].equals("first") ? CameraType.FIRST_PERSON : w[1].equals("front") ? CameraType.THIRD_PERSON_FRONT : CameraType.THIRD_PERSON_BACK); break;
                case "hidegui": Compat.hud(mc, !w[1].equals("1")); break;
                case "inv": Compat.setScreen(mc, new InventoryScreen(mc.player)); break;
                case "close": Compat.setScreen(mc, null); break;
                case "press": {
                    var sc = Compat.screen(mc);
                    if (sc != null) for (var c : sc.children())
                        if (c instanceof net.minecraft.client.gui.components.Button b && b.isActive() && b.getMessage().getString().equals(rest)) { b.onPress(null); break; }
                    break;
                }
                case "pause": mc.pauseGame(false); break;
                case "cursor": {
                    double s = mc.getWindow().getGuiScale();
                    MouseHandlerAccessor m = (MouseHandlerAccessor) mc.mouseHandler;
                    m.aqualis$setX(Double.parseDouble(w[1]) * s); m.aqualis$setY(Double.parseDouble(w[2]) * s); break;
                }
                case "click": Cps.left(); SwordTrail.swing(); Compat.swing(mc.player); break;
                case "rclick": Cps.right(); break;
                case "usestart": mc.options.keyUse.setDown(true); mc.gameMode.useItem(mc.player, InteractionHand.MAIN_HAND); break;
                case "packs": {
                    java.util.List<String> ids = new java.util.ArrayList<>(java.util.List.of("vanilla", "xenion-client"));
                    for (int i = 1; i < w.length; i++) ids.add(w[i]);
                    mc.getResourcePackRepository().setSelected(ids);
                    mc.reloadResourcePacks();
                    break;
                }
                case "clearchat": Compat.chat(mc).clearMessages(false); break;
                case "profile": mc.debugClientMetricsStart(m -> { System.out.println("[AQPROF] " + m.getString()); System.out.flush(); }); break;
                case "bench": if (w[1].equals("start")) benchStart(w[2]); else benchStop(); break;
                case "audit": // loads every class our hooks touch, so one that doesn't fit this version shows now and not in someone's game
                    org.spongepowered.asm.mixin.MixinEnvironment.getCurrentEnvironment().audit(); System.out.println("[AQDEMO] audited"); break;
                case "quit": mc.stop(); break;
                default: System.out.println("[AQDEMO] unknown: " + line);
            }
        } catch (RuntimeException | LinkageError e) {
            System.out.println("[AQDEMO] failed: " + line + " " + e);
        }
    }

    private static KeyMapping key(Minecraft mc, String name) {
        return switch (name) {
            case "forward" -> mc.options.keyUp;
            case "back" -> mc.options.keyDown;
            case "left" -> mc.options.keyLeft;
            case "right" -> mc.options.keyRight;
            case "jump" -> mc.options.keyJump;
            case "sprint" -> mc.options.keySprint;
            case "sneak" -> mc.options.keyShift;
            case "attack" -> mc.options.keyAttack;
            case "use" -> mc.options.keyUse;
            default -> throw new IllegalArgumentException(name);
        };
    }
}
