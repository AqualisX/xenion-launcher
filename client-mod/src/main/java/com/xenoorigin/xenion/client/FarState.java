package com.xenoorigin.xenion.client;

import net.minecraft.client.renderer.entity.state.EntityRenderState;

/** What FPS boost remembers on a mob: how it was drawn last, and when that was worked out. */
public interface FarState {
    EntityRenderState aqualis$drawn();
    long aqualis$drawnAt();
    void aqualis$drawn(EntityRenderState state, long at);
}
