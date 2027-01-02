package com.xenoorigin.xenion.client.mixin;

import com.xenoorigin.xenion.client.Freelook;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Freelook: looking around turns the camera, not the player. And who is left out of a crowd. */
@Mixin(Entity.class)
public abstract class EntityMixin implements com.xenoorigin.xenion.client.FarState {
    @org.spongepowered.asm.mixin.Unique private net.minecraft.client.renderer.entity.state.EntityRenderState aqualis$drawn;
    @org.spongepowered.asm.mixin.Unique private long aqualis$drawnAt;

    @Override public net.minecraft.client.renderer.entity.state.EntityRenderState aqualis$drawn() { return aqualis$drawn; }
    @Override public long aqualis$drawnAt() { return aqualis$drawnAt; }
    @Override public void aqualis$drawn(net.minecraft.client.renderer.entity.state.EntityRenderState state, long at) { aqualis$drawn = state; aqualis$drawnAt = at; }

    @Inject(method = "turn", at = @At("HEAD"), cancellable = true)
    private void aqualis$freelook(double dx, double dy, CallbackInfo ci) {
        if (Freelook.holding() && (Object) this == Minecraft.getInstance().player) {
            Freelook.turn(dx, dy);
            ci.cancel();
        }
    }

    /** FPS boost in a crowd: the players furthest off aren't drawn. */
    @Inject(method = "shouldRender", at = @At("HEAD"), cancellable = true)
    private void aqualis$crowd(double x, double y, double z, org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable<Boolean> cir) {
        if (com.xenoorigin.xenion.client.Crowd.left(((Entity) (Object) this).getId())) cir.setReturnValue(false);
    }
}
