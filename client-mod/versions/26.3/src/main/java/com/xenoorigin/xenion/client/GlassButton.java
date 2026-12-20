package com.xenoorigin.xenion.client;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;

/** A button drawn with {@link Glass}: rounded, tinted by the player's theme, with an eased hover. */
public class GlassButton extends Button {
    private final Glass.Kind kind;
    private final String icon;
    private float hover;
    private long last;

    public GlassButton(int x, int y, int w, int h, Component label, OnPress press, Glass.Kind kind) {
        this(x, y, w, h, label, press, kind, "");
    }

    public GlassButton(int x, int y, int w, int h, Component label, OnPress press, Glass.Kind kind, String icon) {
        super(x, y, w, h, label, press, DEFAULT_NARRATION);
        this.kind = kind;
        this.icon = icon == null ? "" : icon;
    }

    @Override
    protected void extractContents(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
        long now = System.nanoTime();
        float dt = last == 0 ? 0f : (now - last) / 1e9f;
        last = now;
        hover = Glass.ease(hover, isHoveredOrFocused() && active ? 1f : 0f, dt);
        Glass.button(g, getX(), getY(), getWidth(), getHeight(), getMessage().getString(), kind, hover, active, icon);
    }
}
