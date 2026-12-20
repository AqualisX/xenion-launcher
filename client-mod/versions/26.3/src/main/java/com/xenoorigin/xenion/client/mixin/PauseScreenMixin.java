package com.xenoorigin.xenion.client.mixin;

import com.xenoorigin.xenion.client.AqualisPause;
import com.xenoorigin.xenion.client.FlatButton;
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
import java.util.function.Supplier;

/**
 * Swaps the game menu's buttons for the Aqualis pause menu: a panel on the left with the logo
 * and Back to Game, Aqualis Settings, Waypoints, Advancements, Statistics, Options,
 * Open to LAN / Player Reporting, Discord and Disconnect. The buttons do what the game's own do.
 * Turned off in the Client menu, the game's own menu shows instead.
 */
@Mixin(PauseScreen.class)
public abstract class PauseScreenMixin extends Screen {
    @Shadow @Final private boolean showPauseMenu;
    @Shadow private Button disconnectButton;
    @Unique private boolean aqualis$active;
    @Unique private int aqualis$top;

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
        if (showPauseMenu && aqualis$active) AqualisPause.render(g, font, width, height, aqualis$top);
    }

    @Unique
    private void aqualis$build() {
        int pw = AqualisPause.panelWidth(width);
        int x = 14, bw = pw - 28, half = (bw - 4) / 2, h = 20, gap = 5;
        boolean linked = AqualisPause.linked();
        boolean lan = minecraft.hasSingleplayerServer() && minecraft.getSingleplayerServer() != null
            && !minecraft.getSingleplayerServer().isPublished();
        boolean local = minecraft.isLocalServer();

        // back, advancements+stats, options(+LAN/reporting), disconnect; with the launcher: settings, waypoints, Discord
        // a pair goes on two rows when either label would be cut short at half width (small screens, long words)
        Component adv = Component.translatable("gui.advancements"), stats = Component.translatable("gui.stats");
        Component opts = Component.translatable("menu.options");
        Component second = lan ? Component.translatable("options.worldOptions.button") : !local ? Component.translatable("menu.playerReporting") : null;
        boolean splitTop = !aqualis$fits(adv, half) || !aqualis$fits(stats, bw - half - 4);
        boolean splitOpts = second != null && (!aqualis$fits(opts, half) || !aqualis$fits(second, bw - half - 4));
        int count = 4 + (linked ? 3 : 0) + (splitTop ? 1 : 0) + (splitOpts ? 1 : 0);
        int total = count * (h + gap) + 6;
        int head = AqualisPause.header(height);
        int top = Math.max(head + 8, (height - total) / 2 + head / 3);
        if (top + total > height - 16) top = Math.max(head, height - 16 - total);
        aqualis$top = top;

        int[] y = {top};
        Runnable next = () -> y[0] += h + gap;

        aqualis$add(new FlatButton(x, y[0], bw, h, Component.translatable("menu.returnToGame"), b -> {
            minecraft.gui.setScreen(null);
            minecraft.mouseHandler.grabMouse();
        }, Kind.PRIMARY));
        next.run();
        if (linked) {
            aqualis$add(new FlatButton(x, y[0], bw, h, Component.literal("Aqualis Settings"), b -> AqualisPause.ask("menu"), Kind.NORMAL));
            next.run();
            aqualis$add(new FlatButton(x, y[0], bw, h, Component.literal("Waypoints"), b -> AqualisPause.ask("waypoints"), Kind.NORMAL));
            next.run();
        }
        aqualis$pair(adv, () -> new AdvancementsScreen(minecraft.player.connection.getAdvancements(), this),
            stats, () -> new StatsScreen(this, minecraft.player.getStats()), x, y, bw, half, h, splitTop, next);
        next.run();
        if (second == null) {
            aqualis$add(aqualis$open(opts, () -> new OptionsScreen(this, minecraft.options), x, y[0], bw, h));
        } else {
            Supplier<Screen> other = lan ? () -> new WorldOptionsScreen(this, minecraft.level) : () -> new SocialInteractionsScreen(this);
            aqualis$pair(opts, () -> new OptionsScreen(this, minecraft.options), second, other, x, y, bw, half, h, splitOpts, next);
        }
        next.run();
        if (linked) {
            aqualis$add(new FlatButton(x, y[0], bw, h, Component.literal("Discord"), b -> AqualisPause.ask("discord"), Kind.NORMAL));
            next.run();
        }
        y[0] += 6;
        Button quit = new FlatButton(x, y[0], bw, h, CommonComponents.disconnectButtonLabel(local), b -> {
            b.active = false;
            minecraft.getReportingContext().draftReportHandled(minecraft, this,
                () -> minecraft.disconnectFromWorld(ClientLevel.DEFAULT_QUIT_MESSAGE), true);
        }, Kind.DANGER);
        disconnectButton = quit;
        aqualis$add(quit);
    }

    @Unique
    private boolean aqualis$fits(Component label, int w) { return font.width(label) + 8 <= w; }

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
