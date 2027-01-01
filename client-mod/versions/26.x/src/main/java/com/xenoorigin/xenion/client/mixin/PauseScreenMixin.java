package com.xenoorigin.xenion.client.mixin;

import com.llamalad7.mixinextras.sugar.Local;
import com.xenoorigin.xenion.client.Compat;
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

/**
 * Swaps the game menu's buttons for the Fenix pause menu: the player on the left and a glass
 * sheet on the right. A big Back to Game, then a tile with an icon for each place to go, two to a
 * row, and Save &amp; Quit with Discord beside it at the bottom. The buttons do what the game's own
 * do. With "Classic pause menu" in the Client menu the game's own menu shows instead.
 */
@Mixin(PauseScreen.class)
public abstract class PauseScreenMixin extends Screen {
    @Shadow @Final private boolean showPauseMenu;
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

        Button back = new FlatButton(0, 0, 0, 0, Component.translatable("menu.returnToGame"), b -> {
            minecraft.gui.setScreen(null);
            minecraft.mouseHandler.grabMouse();
        }, Kind.PRIMARY, Glass.PLAY);
        List<Button> tiles = new ArrayList<>();
        if (linked) tiles.add(aqualis$ask("Fenix Menu", "menu", Glass.SETTINGS));
        tiles.add(aqualis$open(Component.translatable("menu.options"), Glass.OPTIONS, () -> new OptionsScreen(this, minecraft.options)));
        if (linked) tiles.add(aqualis$ask("Waypoints", "waypoints", Glass.WAYPOINTS));
        if (host) {
            // 26.3 folds Open to LAN into World Options
            tiles.add(aqualis$open(Component.translatable("options.worldOptions.button"), Glass.WORLD, () -> new WorldOptionsScreen(this, minecraft.level)));
        } else if (!local) {
            tiles.add(aqualis$open(Component.translatable("menu.playerReporting"), Glass.REPORT, () -> new SocialInteractionsScreen(this)));
        }
        tiles.add(aqualis$open(Component.translatable("gui.advancements"), Glass.TROPHY, () -> new AdvancementsScreen(minecraft.player.connection.getAdvancements(), this)));
        tiles.add(aqualis$open(Component.translatable("gui.stats"), Glass.STATS, () -> new StatsScreen(this, minecraft.player.getStats())));
        Button quit = new FlatButton(0, 0, 0, 0, CommonComponents.disconnectButtonLabel(local), b -> {
            b.active = false;
            minecraft.getReportingContext().draftReportHandled(minecraft, this,
                () -> minecraft.disconnectFromWorld(ClientLevel.DEFAULT_QUIT_MESSAGE), true);
        }, Kind.DANGER, Glass.QUIT);
        Compat.quitButton((PauseScreen) (Object) this, quit);

        // sizes: tiles get lower on short screens (their icon moves beside the name) so everything fits
        int sx = AqualisPause.sheetX(width), x = sx + AqualisPause.PAD, bw = AqualisPause.sheetWidth(width) - 2 * AqualisPause.PAD;
        int lines = (tiles.size() + 1) / 2, gap = 5, big = 28, low = 22, apart = 10;
        int room = height - 20 - AqualisPause.HEAD - big - low - 2 * apart;
        int th = Math.min(42, (room + gap) / lines - gap);
        if (th < 32) th = Math.max(16, Math.min(24, th));
        if (th < 20) { big = 20; low = 18; gap = 3; apart = 6; }
        int total = big + apart + lines * (th + gap) - gap + apart + low;
        int top = Math.max(8 + AqualisPause.HEAD, (height - total) / 2 + AqualisPause.HEAD / 2);
        aqualis$top = top;

        back.setRectangle(bw, big, x, top);
        addRenderableWidget(back);
        int y = top + big + apart, half = (bw - gap) / 2;
        for (int i = 0; i < tiles.size(); i++) {
            boolean alone = i == tiles.size() - 1 && i % 2 == 0; // the last one of an odd number takes the whole row
            Button b = tiles.get(i);
            b.setRectangle(alone ? bw : half, th, i % 2 == 0 ? x : x + bw - half, y + i / 2 * (th + gap));
            addRenderableWidget(b);
        }
        y += lines * (th + gap) - gap + apart;
        int side = linked ? low + 6 + gap : 0;
        quit.setRectangle(bw - side, low, x, y);
        addRenderableWidget(quit);
        if (linked) {
            Button discord = aqualis$ask("Discord", "discord", Glass.DISCORD);
            discord.setRectangle(low + 6, low, x + bw - low - 6, y);
            addRenderableWidget(discord);
        }
    }

    @Unique
    private Button aqualis$ask(String label, String action, int icon) {
        return new FlatButton(0, 0, 0, 0, Component.literal(label), b -> AqualisPause.ask(action), Kind.NORMAL, icon);
    }

    @Unique
    private Button aqualis$open(Component label, int icon, java.util.function.Supplier<Screen> screen) {
        return new FlatButton(0, 0, 0, 0, label, b -> minecraft.gui.setScreen(screen.get()), Kind.NORMAL, icon);
    }
}
