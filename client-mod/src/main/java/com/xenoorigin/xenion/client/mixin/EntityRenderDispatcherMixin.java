package com.xenoorigin.xenion.client.mixin;

import com.xenoorigin.xenion.client.Crowd;
import com.xenoorigin.xenion.client.FarState;
import com.xenoorigin.xenion.client.FpsBoost;
import com.xenoorigin.xenion.shared.FarPace;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** FPS boost: mobs further off (and the plain players of a crowd) keep their last pose for a few frames; only their place is new. */
@Mixin(EntityRenderDispatcher.class)
public abstract class EntityRenderDispatcherMixin {
    @Shadow public abstract double distanceToSqr(Entity entity);

    @Inject(method = "extractEntity", at = @At("HEAD"), cancellable = true)
    private void aqualis$keep(Entity e, float partial, CallbackInfoReturnable<EntityRenderState> cir) {
        if (!aqualis$may(e)) return;
        FarState f = (FarState) e;
        EntityRenderState s = f.aqualis$drawn();
        if (s == null) return;
        double d = distanceToSqr(e);
        if (FarPace.due(e.getId(), d, f.aqualis$drawnAt(), System.currentTimeMillis()) || s.isInvisible != e.isInvisible()) return;
        s.x = Mth.lerp(partial, e.xOld, e.getX());
        s.y = Mth.lerp(partial, e.yOld, e.getY());
        s.z = Mth.lerp(partial, e.zOld, e.getZ());
        s.distanceToCameraSq = d;
        cir.setReturnValue(s);
    }

    @Inject(method = "extractEntity", at = @At("RETURN"))
    private void aqualis$remember(Entity e, float partial, CallbackInfoReturnable<EntityRenderState> cir) {
        FarState f = (FarState) e;
        EntityRenderState s = cir.getReturnValue();
        if (aqualis$may(e)) { if (s != f.aqualis$drawn()) f.aqualis$drawn(s, System.currentTimeMillis()); }
        else if (f.aqualis$drawn() != null) f.aqualis$drawn(null, 0);
    }

    /** Hurt, dying, riding and led ones are always drawn as they are: that is what you look for. */
    private static boolean aqualis$may(Entity e) {
        if (!FpsBoost.farCalm() || !(e instanceof LivingEntity l) || l.hurtTime > 0 || l.deathTime > 0 || e.isPassenger() || e.isVehicle()) return false;
        return e instanceof Mob m ? !m.isLeashed() : Crowd.plain(e.getId());
    }
}
