package com.xenoorigin.xenion.client.mixin;

import com.xenoorigin.xenion.client.KillState;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

/** Carries the kill animation on a dying entity's render state (see {@link com.xenoorigin.xenion.client.KillFx}). */
@Mixin(LivingEntityRenderState.class)
public abstract class LivingEntityRenderStateMixin implements KillState {
    @Unique private String aqualis$killStyle;
    @Unique private float aqualis$killTime = -1f;

    @Override public void aqualis$set(String style, float time) { aqualis$killStyle = style; aqualis$killTime = time; }
    @Override public String aqualis$style() { return aqualis$killStyle; }
    @Override public float aqualis$time() { return aqualis$killTime; }
}
