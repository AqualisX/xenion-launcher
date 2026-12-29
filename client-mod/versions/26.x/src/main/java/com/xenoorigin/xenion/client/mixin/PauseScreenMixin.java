package com.xenoorigin.xenion.client.mixin;

import com.llamalad7.mixinextras.sugar.Local;
import com.xenoorigin.xenion.client.Compat;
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
import java.util.List;

/**
 * Swaps the game menu's buttons for the Fenix pause menu: the player on the left and a glass
 * sheet on the right with one column: Back to Game, Options, World Options, Host World (or Player
 * Reporting on a server), Advancements, Statistics, More (opens Fenix Settings, Waypoints and
 * Discord in place) and Save &amp; Quit at the bottom. The buttons do what the game's own do. With
 * "Classic pause menu" in the Client menu the game's own menu shows instead.
 */
@Mixin(PauseScreen.class)
public abstract class PauseScreenMixin extends Screen {
    @Shadow @Final private boolean showPauseMenu;
    @Unique private boolean aqualis$active;
    @Unique private boolean aqualis$moreOpen;
    @Unique private int aqualis$top;

    protected PauseScreenMixin(Component title) { super(title); }

    @Inject(method = "createPauseMenu", at = @At("HEAD"), cancellable = true)
    private void aqualis$menu(CallbackInfo ci) {
        aqualis$active = AqualisPause.enabled();
        if (!aqualis$active) return;
        ci.cancel();
        aqualis$build();
    }

    /** The game's "Game Menu" title would sit over the world; the sheet has its own name. */
    @Inject(method = "init", at = @At("TAIL"))
    private void aqualis$dropTitle(CallbackInfo ci) {
        if (!showPauseMenu || !aqualis$active) return;
        for (GuiEventListener c : new ArrayList<>(children())) if (c instanceof StringWidget) removeWidget(c);
    }

    @Inject(method = "extractRenderState", at = @At("HEAD"))
    private void aqualis$sheet(CallbackInfo ci, @Local(argsOnly = true) GuiGraphicsExtractor g) {
        if (showPauseMenu && aqualis$active) AqualisPause.render(g, font, width, height, aqualis$top);
    }

    @Unique
    private void aqualis$build() {
        boolean linked = AqualisPause.linked();
        boolean local = minecraft.isLocalServer();
        boolean host = minecraft.hasSingleplayerServer() && minecraft.getSingleplayerServer() != null;

        // the column, top to bottom; Save & Quit is added on its own at the bottom
        List<Button> rows = new ArrayList<>();
        rows.add(new FlatButton(0, 0, 0, 0, Component.translatable("menu.returnToGame"), b -> {
            minecraft.gui.setScreen(null);
            minecraft.mouseHandler.grabMouse();
        }, Kind.PRIMARY));
        rows.add(aqualis$open(Component.translatable("menu.options"), () -> new OptionsScreen(this, minecraft.options)));
        if (host) {
            rows.add(aqualis$open(Component.translatable("options.worldOptions.button"), () -> new WorldOptionsScreen(this, minecraft.level)));
            // 26.3 folds Open to LAN into World Options, so Host World opens the same screen
            rows.add(aqualis$open(Component.literal("Host World"), () -> new WorldOptionsScreen(this, minecraft.level)));
        } else if (!local) {
            rows.add(aqualis$open(Component.translatable("menu.playerReporting"), () -> new SocialInteractionsScreen(this)));
        }
        rows.add(aqualis$open(Component.translatable("gui.advancements"), () -> new AdvancementsScreen(minecraft.player.connection.getAdvancements(), this)));
        rows.add(aqualis$open(Component.translatable("gui.stats"), () -> new StatsScreen(this, minecraft.player.getStats())));
        int sub = -1;
        if (linked) {
            rows.add(new FlatButton(0, 0, 0, 0, Component.literal(aqualis$moreOpen ? "Less" : "More"), b -> {
                aqualis$moreOpen = !aqualis$moreOpen;
                rebuildWidgets();
            }, Kind.NORMAL));
            if (aqualis$moreOpen) {
                sub = rows.size();
                rows.add(aqualis$ask("Fenix Settings", "menu"));
                rows.add(aqualis$ask("Waypoints", "waypoints"));
                rows.add(aqualis$ask("Discord", "discord"));
            }
        }
        Button quit = new FlatButton(0, 0, 0, 0, CommonComponents.disconnectButtonLabel(local), b -> {
            b.active = false;
            minecraft.getReportingContext().draftReportHandled(minecraft, this,
                () -> minecraft.disconnectFromWorld(ClientLevel.DEFAULT_QUIT_MESSAGE), true);
        }, Kind.DANGER);
        Compat.quitButton((PauseScreen) (Object) this, quit);

        // sizes: shrink the rows on short screens so the whole column fits
        int sx = AqualisPause.sheetX(width), x = sx + AqualisPause.PAD, bw = AqualisPause.sheetWidth(width) - 2 * AqualisPause.PAD;
        int h = 20, gap = 4, quitGap = 10;
        int room = height - 16 - AqualisPause.HEAD;
        if ((rows.size() + 1) * (h + gap) + quitGap > room) { h = 17; gap = 3; quitGap = 6; }
        if ((rows.size() + 1) * (h + gap) + quitGap > room) { h = 15; gap = 2; quitGap = 4; }
        int total = (rows.size() + 1) * (h + gap) - gap + quitGap;
        int top = Math.max(8 + AqualisPause.HEAD, (height - total) / 2 + AqualisPause.HEAD / 2);
        aqualis$top = top;

        int y = top;
        for (int i = 0; i < rows.size(); i++) {
            Button b = rows.get(i);
            int indent = sub >= 0 && i >= sub ? 10 : 0;
            b.setRectangle(bw - indent, h, x + indent, y);
            addRenderableWidget(b);
            y += h + gap;
        }
        quit.setRectangle(bw, h, x, y - gap + quitGap);
        addRenderableWidget(quit);
    }

    @Unique
    private Button aqualis$ask(String label, String action) {
        return new FlatButton(0, 0, 0, 0, Component.literal(label), b -> AqualisPause.ask(action), Kind.NORMAL);
    }

    @Unique
    private Button aqualis$open(Component label, java.util.function.Supplier<Screen> screen) {
        return new FlatButton(0, 0, 0, 0, label, b -> minecraft.gui.setScreen(screen.get()), Kind.NORMAL);
    }
}
