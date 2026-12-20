package com.xenoorigin.xenion.client;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;
import net.minecraft.core.NonNullList;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.level.block.ShulkerBoxBlock;

import java.util.List;

/**
 * Shulker Box Preview: hovering a shulker box in an inventory shows what is inside as the box's own
 * 9 x 3 grid, in the box's colour, instead of the game's short text list.
 */
public final class ShulkerPreview implements ClientTooltipComponent {
    private static final int SLOT = 18;
    private static final int PAD = 4;
    /** The plain (undyed) shulker box purple. */
    private static final int PLAIN = 0xFF8C6A9E;

    private final NonNullList<ItemStack> items = NonNullList.withSize(27, ItemStack.EMPTY);
    private final int tint;

    private ShulkerPreview(ItemContainerContents contents, int tint) {
        contents.copyInto(items);
        this.tint = tint;
    }

    /** A preview for [stack], or null when it isn't a shulker box with something in it (or the tool is off). */
    public static ShulkerPreview of(ItemStack stack) {
        if (!AqualisConfig.on("shulker_preview")) return null;
        if (!(stack.getItem() instanceof BlockItem bi) || !(bi.getBlock() instanceof ShulkerBoxBlock box)) return null;
        ItemContainerContents c = stack.get(DataComponents.CONTAINER);
        if (c == null || !c.nonEmptyItems().iterator().hasNext()) return null;
        DyeColor dye = box.getColor();
        return new ShulkerPreview(c, dye == null ? PLAIN : 0xFF000000 | dye.getTextureDiffuseColor());
    }

    /** The game's own "Diamond x64 / and 3 more..." lines, which the grid replaces. */
    public static boolean isContentsLine(Component line) {
        return line.getContents() instanceof TranslatableContents t
            && (t.getKey().equals("item.container.item_count") || t.getKey().equals("item.container.more_items"));
    }

    public static void dropContentsLines(List<Component> lines) {
        lines.removeIf(ShulkerPreview::isContentsLine);
    }

    @Override public int getHeight(Font font) { return 3 * SLOT + PAD * 2 + 2; }
    @Override public int getWidth(Font font) { return 9 * SLOT + PAD * 2; }

    @Override
    public void extractImage(Font font, int x, int y, int w, int h, GuiGraphicsExtractor g) {
        int gw = 9 * SLOT + PAD * 2, gh = 3 * SLOT + PAD * 2;
        int y0 = y + 2;
        // frame in the box's colour, a darker inside, and darker wells for the slots
        g.fill(x, y0, x + gw, y0 + gh, shade(tint, 0.55f));
        g.fill(x + 1, y0 + 1, x + gw - 1, y0 + gh - 1, shade(tint, 0.85f));
        for (int i = 0; i < 27; i++) {
            int sx = x + PAD + (i % 9) * SLOT, sy = y0 + PAD + (i / 9) * SLOT;
            g.fill(sx, sy, sx + SLOT - 1, sy + SLOT - 1, shade(tint, 0.42f));
            g.fill(sx, sy + SLOT - 2, sx + SLOT - 1, sy + SLOT - 1, shade(tint, 0.3f));
        }
        for (int i = 0; i < 27; i++) {
            ItemStack s = items.get(i);
            if (s.isEmpty()) continue;
            int sx = x + PAD + (i % 9) * SLOT, sy = y0 + PAD + (i / 9) * SLOT;
            g.item(s, sx, sy);
            g.itemDecorations(font, s, sx, sy);
        }
    }

    private static int shade(int argb, float k) {
        int r = (int) (((argb >> 16) & 255) * k), gr = (int) (((argb >> 8) & 255) * k), b = (int) ((argb & 255) * k);
        return 0xFF000000 | (r << 16) | (gr << 8) | b;
    }
}
