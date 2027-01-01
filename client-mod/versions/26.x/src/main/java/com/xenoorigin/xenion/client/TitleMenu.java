package com.xenoorigin.xenion.client;

import com.xenoorigin.xenion.client.mixin.PlayerSkinWidgetAccessor;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.PlainTextButton;
import net.minecraft.client.gui.components.PlayerSkinWidget;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.PlayerSkin;

import java.lang.ref.WeakReference;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.Supplier;

/**
 * The Fenix main menu: your island from the launcher behind it (see {@link MenuScene}), you standing on it, and
 * the game's own buttons on a glass sheet at the right, in the same place as the pause menu's. The buttons stay
 * the game's (and other mods') own: they are only moved and painted here, so they do what they always did.
 */
public final class TitleMenu {
    /** One button on the sheet and where it belongs. */
    private record Placed(AbstractWidget w, int x, int order) {}

    private static final float[] bit = new float[5];
    private static WeakReference<Screen> shown = new WeakReference<>(null);
    private static List<Placed> placed = List.of();
    private static PlayerSkinWidget you;
    private static Supplier<Boolean> dressed;
    /** You are in your own skin by now, so you can be seen. */
    private static boolean there;
    private static long opened;
    private static int top;
    private static String version;

    private TitleMenu() {}

    /** The Fenix main menu is what's on screen. */
    public static boolean active() {
        Minecraft mc = Minecraft.getInstance();
        return AqualisConfig.on("title_screen") && Compat.screen(mc) instanceof TitleScreen && !mc.isDemo();
    }

    /** Seconds since the menu came up. */
    private static double age() { return (System.nanoTime() - opened) / 1e9; }

    private static boolean still() { MenuScene.Look l = MenuScene.look(); return l != null && l.still(); }

    // ---- the scene

    /** Draws your island over the whole screen. False: there is no picture, the game draws its own. */
    public static boolean scene(GuiGraphicsExtractor g, int width, int height) {
        MenuScene.Look l = AqualisConfig.on("title_screen") ? MenuScene.look() : null;
        if (l == null) return false;
        if (!active()) { // behind the menu's other screens it is out of focus
            picture(g, MenuScene.FROST, MenuScene.FROST_W, MenuScene.frostHeight(), MenuScene.cover(width, height) * MenuScene.width() / MenuScene.FROST_W, width, height);
            return true;
        }
        float near = l.still() ? 1f : 1.05f - 0.05f * MenuScene.settle(age() / 2.2);
        picture(g, MenuScene.PICTURE, MenuScene.width(), MenuScene.height(), MenuScene.cover(width, height) * near, width, height);
        if (!l.still()) drift(g, l, width, height);
        return true;
    }

    /** A picture this large, from the middle of the screen. */
    private static void picture(GuiGraphicsExtractor g, Identifier id, int w, int h, float scale, int width, int height) {
        g.pose().pushMatrix();
        g.pose().translate(width / 2f, height / 2f);
        g.pose().scale(scale, scale);
        g.pose().translate(-w / 2f, -h / 2f);
        g.blit(Compat.TEXTURED, id, 0, 0, 0f, 0f, w, h, w, h, w, h);
        g.pose().popMatrix();
    }

    private static void drift(GuiGraphicsExtractor g, MenuScene.Look l, int width, int height) {
        double t = System.nanoTime() / 1e9 % 100_000;
        boolean flat = l.drift() == MenuScene.Drift.PETALS || l.drift() == MenuScene.Drift.LEAVES;
        for (int i = 0; i < MenuScene.BITS; i++) {
            MenuScene.bit(l.drift(), i, t, bit);
            int a = Math.round(bit[4] * 255);
            if (a < 6) continue;
            g.pose().pushMatrix();
            g.pose().translate(bit[0] * width, bit[1] * height);
            if (flat) g.pose().rotate(bit[3]);
            float k = bit[2] / 8f;
            g.pose().scale(k, flat ? k * (0.45f + 0.35f * (float) Math.abs(Math.sin(bit[3] * 0.8))) : k); // turning over as it falls
            Glass.box(g, -4, -4, 8, 8, 4, a << 24 | MenuScene.colour(l.drift(), i, l.night()));
            g.pose().popMatrix();
        }
    }

    // ---- the sheet

    /** The glass at the right with the name on it: your island shows through it, blurred. */
    public static void sheet(GuiGraphicsExtractor g, int width, int height) {
        int slide = Math.round((1 - in(0)) * 40), sx = AqualisPause.sheetX(width) + slide;
        if (MenuScene.look() != null && GlassTheme.style() != GlassTheme.Style.BLOCK) {
            g.enableScissor(sx, 0, width, height);
            picture(g, MenuScene.FROST, MenuScene.FROST_W, MenuScene.frostHeight(), MenuScene.cover(width, height) * MenuScene.width() / MenuScene.FROST_W, width, height);
            g.disableScissor();
        }
        Glass.panel(g, sx, -16, width - sx + 16 + 40, height + 32);
        int lw = 22, lh = lw * AqualisPause.LOGO_H / AqualisPause.LOGO_W, hx = sx + AqualisPause.PAD, hy = top - HEAD + 2;
        g.blit(Compat.TEXTURED, GlassTheme.light() ? AqualisPause.LOGO_INK : AqualisPause.LOGO, hx, hy, 0f, 0f, lw, lh, AqualisPause.LOGO_W, AqualisPause.LOGO_H, AqualisPause.LOGO_W, AqualisPause.LOGO_H);
        Glass.draw(g, "Fenix Client", hx + lw + 7, hy + 1, GlassTheme.text(), Glass.Weight.SEMIBOLD);
        Glass.draw(g, version(), hx + lw + 7, hy + 12, GlassTheme.textDim(), Glass.Weight.REGULAR);
        name(g, width, height);
    }

    /** Buttons up to this wide only have an icon. */
    private static final int SMALL = 24;

    /** Room for the name above the first button. */
    private static final int HEAD = 34;

    /** How far the {@code n}th thing on the sheet has come in, 0 to 1. */
    private static float in(int n) { return still() ? 1f : MenuScene.settle((age() - 0.10 - n * 0.045) / 0.55); }

    /** Your name on a small piece of glass over your head. */
    private static void name(GuiGraphicsExtractor g, int width, int height) {
        MenuScene.Look l = MenuScene.look();
        if (l == null || you == null || !there) return;
        String n = Glass.fit(Minecraft.getInstance().getUser().getName(), 120, Glass.Weight.SEMIBOLD);
        float s = MenuScene.cover(width, height);
        int w = Glass.width(n, Glass.Weight.SEMIBOLD) + 14, cx = Math.round(width / 2f + (l.feetX() - 0.5f) * MenuScene.width() * s);
        int y = Math.max(4, Math.round(height / 2f + (l.headY() - 0.5f) * MenuScene.height() * s) - 22);
        Glass.box(g, cx - w / 2, y, w, 15, 6, GlassTheme.panel());
        Glass.center(g, n, cx, y + 4, GlassTheme.text(), Glass.Weight.SEMIBOLD);
    }

    /**
     * Puts the buttons on the sheet: the game's main ones in their order, the ones other mods added after them,
     * and the small icon buttons in a row at the bottom. Runs once the screen has all of them.
     */
    public static void arrange(Screen screen) {
        if (shown.get() != screen) { shown = new WeakReference<>(screen); opened = System.nanoTime(); }
        List<AbstractWidget> rows = new ArrayList<>(), icons = new ArrayList<>();
        for (GuiEventListener c : screen.children()) {
            if (c instanceof PlayerSkinWidget || !(c instanceof AbstractWidget w) || !Compat.shown(w)) continue;
            if (w instanceof PlainTextButton) { w.setX(2); w.setY(screen.height - 20); } // Mojang's line, over the game's version
            else if (w.getWidth() <= SMALL) icons.add(w);
            else rows.add(w);
        }
        rows.sort(java.util.Comparator.comparingInt(TitleMenu::order));

        int sx = AqualisPause.sheetX(screen.width), x = sx + AqualisPause.PAD, bw = screen.width - sx - 2 * AqualisPause.PAD;
        int h = 22, gap = 5, n = rows.size() + (icons.isEmpty() ? 0 : 1);
        while (h > 14 && n * (h + gap) + HEAD + 16 > screen.height) { h--; if (h % 3 == 0 && gap > 2) gap--; }
        top = Math.max(8 + HEAD, (screen.height - n * (h + gap) + gap + HEAD) / 2);
        List<Placed> all = new ArrayList<>();
        int y = top;
        for (AbstractWidget w : rows) {
            w.setRectangle(bw, h, x, y); all.add(new Placed(w, x, all.size() + 1));
            y += h + gap;
        }
        int ix = x;
        for (AbstractWidget w : icons) {
            int size = Math.min(20, h);
            if (w.getWidth() != 20 || h < 20) w.setSize(size, size);
            w.setX(ix); w.setY(y + 1); all.add(new Placed(w, ix, rows.size() + 1));
            ix += w.getWidth() + 6;
        }
        placed = all;
        frame();
    }

    /** Moves the buttons in with the sheet, one after the other. */
    public static void frame() {
        for (Placed p : placed) p.w.setX(p.x + Math.round((1 - in(p.order)) * 40));
        if (you == null) return;
        there = dressed.get() || age() > 2.5;
        Compat.show(you, there);
        stand();
    }

    private static String key(AbstractWidget w) { return w.getMessage().getContents() instanceof TranslatableContents t ? t.getKey() : ""; }

    private static int order(AbstractWidget w) {
        return switch (key(w)) {
            case "menu.singleplayer" -> 0;
            case "menu.multiplayer" -> 1;
            case "menu.online" -> 2;
            case "menu.options" -> 4;
            case "menu.quit" -> 5;
            default -> 3; // what other mods added
        };
    }

    // ---- buttons, here and on the game's other screens

    /** Buttons are ours: the Fenix main menu is on, and with it the game's plain buttons everywhere. */
    public static boolean glass() { return AqualisConfig.on("title_screen"); }

    /** How far a button is lit, eased from frame to frame. */
    private static final class Lit { float v; long at; }

    private static final Map<AbstractWidget, Lit> lit = new WeakHashMap<>();
    /** The button that was painted last and what it was painted on, for its label. */
    private static AbstractWidget painted;
    private static GuiGraphicsExtractor on;

    private static float lit(AbstractWidget w) {
        Lit l = lit.computeIfAbsent(w, k -> new Lit());
        long now = System.nanoTime();
        l.v = Glass.ease(l.v, w.isActive() && Compat.lit(w) ? 1f : 0f, l.at == 0 ? 0f : Math.min(0.1f, (now - l.at) / 1e9f));
        l.at = now;
        return l.v;
    }

    private static Glass.Kind kind(AbstractWidget w) {
        if (!active()) return Glass.Kind.NORMAL;
        return switch (key(w)) { case "menu.singleplayer" -> Glass.Kind.PRIMARY; case "menu.quit" -> Glass.Kind.DANGER; default -> Glass.Kind.NORMAL; };
    }

    /** Paints one of the game's plain buttons with our glass; its {@link #label} comes next. */
    public static void button(GuiGraphicsExtractor g, AbstractWidget w) {
        if (!active()) back(g, w); // the sheet isn't behind it
        Glass.button(g, w.getX(), w.getY(), w.getWidth(), w.getHeight(), "", kind(w), lit(w), w.isActive(), "");
        painted = w; on = g;
    }

    /** Its words, in our own type. False: it isn't a button we painted. */
    public static boolean label(AbstractWidget w) {
        if (painted != w || on == null) return false;
        Glass.Kind kind = kind(w);
        Glass.Weight weight = kind == Glass.Kind.PRIMARY ? Glass.Weight.SEMIBOLD : Glass.Weight.MEDIUM;
        int colour = !w.isActive() ? GlassTheme.textFaint() : kind == Glass.Kind.PRIMARY ? GlassTheme.onAccent()
            : kind == Glass.Kind.DANGER ? GlassTheme.mix(GlassTheme.text(), 0xFFFF7A7E, lit.get(w).v) : GlassTheme.text();
        words(on, w, colour, weight);
        painted = null; on = null;
        return true;
    }

    private static void words(GuiGraphicsExtractor g, AbstractWidget w, int colour, Glass.Weight weight) {
        String s = Glass.fit(w.getMessage().getString(), w.getWidth() - 8, weight);
        Glass.center(g, s, w.getX() + w.getWidth() / 2, w.getY() + (w.getHeight() - 8) / 2, colour, weight);
    }

    private static void back(GuiGraphicsExtractor g, AbstractWidget w) {
        Glass.box(g, w.getX(), w.getY(), w.getWidth(), w.getHeight(), GlassTheme.radius(1), GlassTheme.panel());
    }

    /** A slider: filled up to where it stands. */
    public static void slider(GuiGraphicsExtractor g, AbstractWidget w, double value) {
        float t = lit(w);
        int x = w.getX(), y = w.getY(), h = w.getHeight(), at = (int) (value * (w.getWidth() - 8)), r = GlassTheme.radius(1);
        back(g, w);
        Glass.box(g, x, y, w.getWidth(), h, r, GlassTheme.card(false));
        if (w.isActive()) {
            Glass.box(g, x, y, at + 8, h, r, GlassTheme.accentAlpha(Math.round(0x59 + 0x33 * t)));
            g.fill(x + at + 3, y + 5, x + at + 5, y + h - 5, GlassTheme.mix(0xB3FFFFFF, 0xFFFFFFFF, t));
        }
        Glass.rim(g, x, y, w.getWidth(), h, r, GlassTheme.mix(GlassTheme.rim(false), GlassTheme.rim(true), t));
        words(g, w, w.isActive() ? GlassTheme.text() : GlassTheme.textFaint(), Glass.Weight.MEDIUM);
    }

    /** A box to type in. The game writes in it in white, so it is dark in every look. */
    public static void field(GuiGraphicsExtractor g, AbstractWidget w) {
        Glass.box(g, w.getX(), w.getY(), w.getWidth(), w.getHeight(), 5, 0xCC120609);
        Glass.rim(g, w.getX(), w.getY(), w.getWidth(), w.getHeight(), 5, w.isFocused() ? GlassTheme.accent() : 0x33FFFFFF);
    }

    // ---- you

    /** You, as large as the picture says and with your feet on its ground; null without a picture. */
    public static PlayerSkinWidget player(Screen screen) {
        you = null;
        MenuScene.Look l = MenuScene.look();
        if (l == null) return null;
        Minecraft mc = Minecraft.getInstance();
        float s = MenuScene.cover(screen.width, screen.height), tall = (l.feetY() - l.headY()) * MenuScene.height() * s;
        int h = Math.round(tall * BOX), w = Math.round(h * 0.8f);
        var profile = mc.getGameProfile();
        Supplier<PlayerSkin> skin = mc.getSkinManager().createLookup(profile, false);
        var worn = mc.getSkinManager().get(profile);
        dressed = worn::isDone;
        you = new PlayerSkinWidget(w, h, mc.getEntityModels(), () -> OwnSkin.apply(skin.get()));
        you.setX(Math.round(screen.width / 2f + (l.feetX() - 0.5f) * MenuScene.width() * s - w / 2f));
        you.setY(Math.round(screen.height / 2f + (l.feetY() - 0.5f) * MenuScene.height() * s - h * (1 + 1 / BOX) / 2f));
        return you;
    }

    /** The box around you, for your height: the widget leaves a little room over and under you. */
    private static final float BOX = 2.125f / 2f / 0.97f;

    /** Standing at ease: you breathe, and look around a little. */
    private static void stand() {
        double t = still() ? 0 : System.nanoTime() / 1e9 % 100_000;
        PlayerSkinWidgetAccessor a = (PlayerSkinWidgetAccessor) you;
        a.aqualis$tilt(-4f); // a drag turns you around, but your feet stay on the ground
        for (ModelPart root : new ModelPart[] { a.aqualis$wide().root(), a.aqualis$slim().root() }) {
            float breath = (float) Math.sin(t * 1.5) * 0.022f, sway = (float) Math.sin(t * 0.8) * 0.045f;
            ModelPart right = root.getChild("right_arm"), left = root.getChild("left_arm"), head = root.getChild("head");
            right.zRot = 0.06f + breath; right.xRot = sway;
            left.zRot = -0.06f - breath; left.xRot = -sway;
            head.yRot = (float) (Math.sin(t * 0.31) * 0.16 + Math.sin(t * 0.83) * 0.05);
            head.xRot = 0.04f + (float) Math.sin(t * 0.47) * 0.04f;
        }
    }

    /** The launcher's version (config/aqualis-version.txt), or the mod's own when the launcher didn't say. */
    static String version() {
        if (version == null) {
            String v = "";
            try {
                Path p = AqualisConfig.dir().resolve("aqualis-version.txt");
                if (Files.isRegularFile(p)) v = Files.readString(p).trim();
            } catch (Exception ignored) { }
            version = v.matches("[0-9]{1,3}(\\.[0-9]{1,3}){1,3}") ? v : AqualisPause.version();
        }
        return version;
    }
}
