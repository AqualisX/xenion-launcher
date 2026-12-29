package com.xenoorigin.xenion.client.mixin;

import com.xenoorigin.xenion.client.ShulkerPreview;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.inventory.SlotWidget;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;
import net.minecraft.client.gui.screens.inventory.tooltip.DefaultTooltipPositioner;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.ArrayList;
import java.util.List;

/** Shulker Box Preview: the box's grid in the tooltip (see {@link ShulkerPreview}). 26.4.1: each slot is its own widget. */
@Mixin(SlotWidget.class)
public abstract class ItemTooltipMixin {
    @Shadow @Final private Slot slot;
    @Shadow @Final protected Minecraft minecraft;

    @Inject(method = "extractTooltipForNextRenderPass", at = @At("HEAD"), cancellable = true)
    private void aqualis$shulkerPreview(GuiGraphicsExtractor g, CallbackInfo ci) {
        SlotWidget self = (SlotWidget) (Object) this;
        if (!slot.isActive() || !slot.hasItem() || !self.isHighlighted()) return;
        if (minecraft.player == null || !minecraft.player.containerMenu.getCarried().isEmpty()) return;
        ItemStack stack = slot.getItem();
        ShulkerPreview preview = ShulkerPreview.of(stack);
        if (preview == null) return;
        List<Component> text = new ArrayList<>(Screen.getTooltipFromItem(minecraft, stack));
        ShulkerPreview.dropContentsLines(text);
        List<ClientTooltipComponent> lines = new ArrayList<>();
        for (Component c : text) lines.add(ClientTooltipComponent.create(c.getVisualOrderText()));
        lines.add(Math.min(1, lines.size()), preview);
        ((GuiGraphicsAccessor) g).aqualis$setTooltip(minecraft.font, lines, g.mouseX(), g.mouseY(), DefaultTooltipPositioner.INSTANCE, stack.get(DataComponents.TOOLTIP_STYLE), false);
        ci.cancel();
    }
}
