package com.xenoorigin.xenion.client;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;

/** A button that draws itself. The game's own drawing method changed between 26.3 and 26.4.1; {@link #paint} is ours. */
abstract class PaintedButton extends Button {
    PaintedButton(int x, int y, int w, int h, Component label, OnPress press) { super(x, y, w, h, label, press, DEFAULT_NARRATION); }

    abstract void paint(GuiGraphicsExtractor g);

    @Override
    protected void extractContents(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) { paint(g); }
}
