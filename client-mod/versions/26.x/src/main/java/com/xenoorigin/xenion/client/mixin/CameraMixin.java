package com.xenoorigin.xenion.client.mixin;

import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.Shadow;
import net.minecraft.world.phys.Vec3;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.Minecraft;
import com.xenoorigin.xenion.client.Arrival;
import com.xenoorigin.xenion.client.Freelook;
import com.xenoorigin.xenion.client.Zoom;
import net.minecraft.client.Camera;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 26.3: the camera works out its own angles and field of view.
 * Freelook: the camera uses its own angles while the player keeps facing ahead.
 * Zoom: scales the field of view the world is drawn with.
 */
@Mixin(Camera.class)
public abstract class CameraMixin {
    @ModifyArg(method = "alignWithEntity", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/Camera;setRotation(FF)V"), index = 0)
    private float aqualis$yaw(float yaw) { return Freelook.active ? Freelook.yaw : yaw; }

    @ModifyArg(method = "alignWithEntity", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/Camera;setRotation(FF)V"), index = 1)
    private float aqualis$pitch(float pitch) { return Freelook.active ? Freelook.pitch : pitch; }

    @Inject(method = "calculateFov", at = @At("RETURN"), cancellable = true)
    private void aqualis$zoom(float partialTicks, CallbackInfoReturnable<Float> cir) {
        float f = Zoom.factor();
        if (f != 1f) cir.setReturnValue(cir.getReturnValueF() * f);
        com.xenoorigin.xenion.client.Waypoints.lastFov = cir.getReturnValueF();
    }

    @Shadow private boolean detached;
    @Shadow protected abstract void setRotation(float yaw, float pitch);
    @Shadow protected abstract void setPosition(Vec3 at);
    @Shadow protected abstract void move(float forward, float up, float left);
    @Shadow private float getMaxZoom(float want) { return want; }

    /** Coming into a world: the camera circles the player on its way to their eyes (see Arrival). */
    @Inject(method = "alignWithEntity", at = @At("TAIL"))
    private void aqualis$arrive(float partial, CallbackInfo ci) {
        if (!(Minecraft.getInstance().player instanceof LocalPlayer p)) return;
        Vec3 eyes = p.getEyePosition(partial);
        Arrival.Shot s = Arrival.frame((yaw, pitch, want) -> { setRotation(yaw, pitch); setPosition(eyes); return getMaxZoom(want); });
        if (s == null) return;
        setRotation(s.yaw(), s.pitch());
        setPosition(eyes);
        move(-getMaxZoom(s.back()), 0f, 0f);
        detached = s.outside();
    }
}
