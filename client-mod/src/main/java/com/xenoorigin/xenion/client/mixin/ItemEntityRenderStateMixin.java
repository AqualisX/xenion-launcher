package com.xenoorigin.xenion.client.mixin;

import com.xenoorigin.xenion.client.ItemGround;
import net.minecraft.client.renderer.entity.state.ItemEntityRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(ItemEntityRenderState.class)
public abstract class ItemEntityRenderStateMixin implements ItemGround {
    @Unique private boolean aqualis$ground;
    @Unique private float aqualis$seed;

    @Override public boolean aqualis$ground() { return aqualis$ground; }
    @Override public float aqualis$seed() { return aqualis$seed; }
    @Override public void aqualis$setGround(boolean ground, float seed) { aqualis$ground = ground; aqualis$seed = seed; }
}
