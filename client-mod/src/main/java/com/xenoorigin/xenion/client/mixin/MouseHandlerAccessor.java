package com.xenoorigin.xenion.client.mixin;

import net.minecraft.client.MouseHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Lets the demo recorder (see Demo) point the mouse at a slot. */
@Mixin(MouseHandler.class)
public interface MouseHandlerAccessor {
    @Accessor("xpos") void aqualis$setX(double x);
    @Accessor("ypos") void aqualis$setY(double y);
}
