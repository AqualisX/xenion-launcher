package com.xenoorigin.xenion.client;

/**
 * Extra fields on a living entity's render state (added by LivingEntityRenderStateMixin): the kill
 * animation it plays this frame and how far along it is, or null when it plays none.
 */
public interface KillState {
    void aqualis$set(String style, float time);
    String aqualis$style();
    float aqualis$time();
}
