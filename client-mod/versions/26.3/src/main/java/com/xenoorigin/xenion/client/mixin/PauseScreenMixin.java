package com.xenoorigin.xenion.client.mixin;

import com.xenoorigin.xenion.client.AqualisPause;
import com.xenoorigin.xenion.client.FlatButton;
import com.xenoorigin.xenion.client.Glass;
import com.xenoorigin.xenion.client.FlatButton.Kind;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.StringWidget;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.WorldOptionsScreen;
import net.minecraft.client.gui.screens.achievement.StatsScreen;
import net.minecraft.client.gui.screens.advancements.AdvancementsScreen;
import net.minecraft.client.gui.screens.options.OptionsScreen;
import net.minecraft.client.gui.screens.social.SocialInteractionsScreen;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/**
 * Swaps the game menu's buttons for the Aqualis pause menu: the player on the left and a glass
 * panel on the right with Back to Game, Options, World Options / Host World (or Player Reporting
 * on a server), Advancements, Statistics, More (Aqualis Settings, Waypoints, Discord) and
 * Save &amp; Quit. The buttons do what the game's own do. With "Classic pause menu" in the Client
 * menu the game's own menu shows instead.
 */
@Mixin(PauseScreen.class)
public abstract class PauseScreenMixin extends Screen {
    @Shadow @Final private boolean showPauseMenu;
    @Shadow private Button disconnectButton;
    @Unique private boolean aqualis$active;
    @Unique private int aqualis$top, aqualis$bottom;
    @Unique private final List<Button> aqualis$moreButtons = new ArrayList<>();
    @Unique private int[] aqualis$moreBox;
    @Unique private boolean aqualis$moreOpen;

    protected PauseScreenMixin(Component title) { super(title); }

    @Inject(method = "createPauseMenu", at = @At("HEAD"), cancellable = true)
    private void aqualis$menu(CallbackInfo ci) {
        aqualis$active = AqualisPause.enabled();
        if (!aqualis$active) return;
        ci.cancel();
        aqualis$build();
    }

    /** The game's "Game Menu" title would sit over the world; the panel has its own name. */
    @Inject(method = "init", at = @At("TAIL"))
    private void aqualis$dropTitle(CallbackInfo ci) {
        if (!showPauseMenu || !aqualis$active) return;
        for (GuiEventListener c : new ArrayList<>(children())) if (c instanceof StringWidget) removeWidget(c);
    }

    @Inject(method = "extractRenderState", at = @At("HEAD"))
    private void aqualis$panel(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta, CallbackInfo ci) {
        if (showPauseMenu && aqualis$active) {
            AqualisPause.render(g, font, width, height, mouseX, mouseY, aqualis$top, aqualis$bottom, aqualis$moreOpen ? aqualis$moreBox : null);
        }
    }

    @Unique
    private void aqualis$build() {
        aqualis$moreButtons.clear();
        aqualis$moreOpen = false;
        int pw = AqualisPause.panelWidth(width);
        int x = AqualisPause.panelX(width) + 12, bw = pw - 24, half = (bw - 4) / 2;
        int h = 20, gap = 5;
        boolean linked = AqualisPause.linked();
        boolean local = minecraft.isLocalServer();
        boolean host = minecraft.hasSingleplayerServer() && minecraft.getSingleplayerServer() != null;

        Component adv = Component.translatable("gui.advancements"), stats = Component.translatable("gui.stats");
        Component worldOpts = Component.translatable("options.worldOptions.button");
        boolean splitStats = !aqualis$fits(adv, half) || !aqualis$fits(stats, bw - half - 4);
        boolean splitHost = !aqualis$fits(worldOpts, half) || !aqualis$fits(Component.literal("Host World"), bw - half - 4);
        int rows = 4 + (linked ? 1 : 0) + 1;
        int room = height - 20 - (8 + AqualisPause.HEAD);
        // a pair goes on two rows only when a label would be cut and the panel still has room
        if (splitStats && (rows + 1) * (h + gap) + 6 > room) splitStats = false; else if (splitStats) rows++;
        boolean hostPair = host && aqualis$pairedHost();
        if (hostPair && splitHost && (rows + 1) * (h + gap) + 6 > room) splitHost = false; else if (hostPair && splitHost) rows++;
        if (rows * (h + gap) + 6 > room) { h = 16; gap = 3; }
        int total = rows * (h + gap) + 6;
        int top = Math.max(8 + AqualisPause.HEAD, (height - total) / 2 + AqualisPause.HEAD / 2);
        if (top + total > height - 20) top = Math.max(8 + AqualisPause.HEAD, height - 20 - total);
        aqualis$top = top;

        int[] y = {top};
        final int step = h + gap;
        Runnable next = () -> y[0] += step;

        aqualis$add(new FlatButton(x, y[0], bw, h, Component.translatable("menu.returnToGame"), b -> {
            minecraft.gui.setScreen(null);
            minecraft.mouseHandler.grabMouse();
        }, Kind.PRIMARY));
        next.run();
        aqualis$add(aqualis$open(Component.translatable("menu.options"), () -> new OptionsScreen(this, minecraft.options), x, y[0], bw, h));
        next.run();
        if (host) {
            // 26.3 folds Open to LAN into World Options, so Host World opens the same screen
            aqualis$pair(worldOpts, () -> new WorldOptionsScreen(this, minecraft.level),
                Component.literal("Host World"), () -> new WorldOptionsScreen(this, minecraft.level), x, y, bw, half, h, splitHost, next);
        } else if (!local) {
            aqualis$add(aqualis$open(Component.translatable("menu.playerReporting"), () -> new SocialInteractionsScreen(this), x, y[0], bw, h));
        } else {
            y[0] -= h + gap;
        }
        next.run();
        aqualis$pair(adv, () -> new AdvancementsScreen(minecraft.player.connection.getAdvancements(), this),
            stats, () -> new StatsScreen(this, minecraft.player.getStats()), x, y, bw, half, h, splitStats, next);
        next.run();
        if (linked) {
            int moreY = y[0];
            aqualis$add(new FlatButton(x, moreY, bw, h, Component.literal("More…"), b -> aqualis$toggleMore(), Kind.NORMAL));
            next.run();
            // the More panel opens to the left of the button, its last row level with it
            String[][] items = {{"Aqualis Settings", "menu"}, {"Waypoints", "waypoints"}, {"Discord", "discord"}};
            int mw = 130, mx = AqualisPause.panelX(width) - mw - 8;
            int mh = items.length * (h + gap) - gap + 16;
            int my = Math.max(8, Math.min(height - 8 - mh, moreY + h + 8 - mh));
            aqualis$moreBox = new int[]{mx, my, mw, mh};
            for (int i = 0; i < items.length; i++) {
                String action = items[i][1];
                Button b = new FlatButton(mx + 8, my + 8 + i * (h + gap), mw - 16, h, Component.literal(items[i][0]), btn -> {
                    aqualis$toggleMore();
                    AqualisPause.ask(action);
                }, Kind.NORMAL);
                b.visible = false;
                aqualis$moreButtons.add(b);
                aqualis$add(b);
            }
        }
        y[0] += 6;
        Button quit = new FlatButton(x, y[0], bw, h, CommonComponents.disconnectButtonLabel(local), b -> {
            b.active = false;
            minecraft.getReportingContext().draftReportHandled(minecraft, this,
                () -> minecraft.disconnectFromWorld(ClientLevel.DEFAULT_QUIT_MESSAGE), true);
        }, Kind.DANGER);
        disconnectButton = quit;
        aqualis$add(quit);
        aqualis$bottom = y[0] + h;
    }

    /** 26.3 shows World Options and Host World side by side. */
    @Unique
    private boolean aqualis$pairedHost() { return true; }

    @Unique
    private void aqualis$toggleMore() {
        aqualis$moreOpen = !aqualis$moreOpen;
        for (Button b : aqualis$moreButtons) b.visible = aqualis$moreOpen;
    }

    @Unique
    private boolean aqualis$fits(Component label, int w) { return Glass.width(label.getString(), Glass.Weight.MEDIUM) + 8 <= w; }

    /** Two buttons side by side, or one under the other when {@code split}. */
    @Unique
    private void aqualis$pair(Component a, Supplier<Screen> sa, Component b, Supplier<Screen> sb,
                              int x, int[] y, int bw, int half, int h, boolean split, Runnable next) {
        if (split) {
            aqualis$add(aqualis$open(a, sa, x, y[0], bw, h));
            next.run();
            aqualis$add(aqualis$open(b, sb, x, y[0], bw, h));
        } else {
            aqualis$add(aqualis$open(a, sa, x, y[0], half, h));
            aqualis$add(aqualis$open(b, sb, x + half + 4, y[0], bw - half - 4, h));
        }
    }

    @Unique
    private Button aqualis$open(Component label, Supplier<Screen> screen, int x, int y, int w, int h) {
        return new FlatButton(x, y, w, h, label, b -> minecraft.gui.setScreen(screen.get()), Kind.NORMAL);
    }

    @Unique
    private void aqualis$add(Button b) { addRenderableWidget(b); }
}
