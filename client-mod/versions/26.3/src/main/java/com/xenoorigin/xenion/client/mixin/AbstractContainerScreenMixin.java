package com.xenoorigin.xenion.client.mixin;

import com.xenoorigin.xenion.client.ShulkerPreview;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;
import net.minecraft.client.gui.screens.inventory.tooltip.DefaultTooltipPositioner;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.ArrayList;
import java.util.List;

/** Shulker Box Preview: the box's grid in the tooltip (see {@link ShulkerPreview}). */
@Mixin(AbstractContainerScreen.class)
public abstract class AbstractContainerScreenMixin extends Screen {
    @Shadow protected Slot hoveredSlot;
    @Shadow protected abstract List<Component> getTooltipFromContainerItem(ItemStack stack);

    protected AbstractContainerScreenMixin(Component title) { super(title); }

    @Inject(method = "extractTooltip", at = @At("HEAD"), cancellable = true)
    private void aqualis$shulkerPreview(GuiGraphicsExtractor g, int x, int y, CallbackInfo ci) {
        if (hoveredSlot == null || !hoveredSlot.hasItem()) return;
        AbstractContainerMenu menu = ((AbstractContainerScreen<?>) (Object) this).getMenu();
        if (!menu.getCarried().isEmpty()) return;
        ItemStack stack = hoveredSlot.getItem();
        ShulkerPreview preview = ShulkerPreview.of(stack);
        if (preview == null) return;
        List<Component> text = new ArrayList<>(getTooltipFromContainerItem(stack));
        ShulkerPreview.dropContentsLines(text);
        List<ClientTooltipComponent> lines = new ArrayList<>();
        for (Component c : text) lines.add(ClientTooltipComponent.create(c.getVisualOrderText()));
        lines.add(Math.min(1, lines.size()), preview);
        Font font = this.font;
        ((GuiGraphicsAccessor) g).aqualis$setTooltip(font, lines, x, y, DefaultTooltipPositioner.INSTANCE, stack.get(DataComponents.TOOLTIP_STYLE), false);
        ci.cancel();
    }
}
