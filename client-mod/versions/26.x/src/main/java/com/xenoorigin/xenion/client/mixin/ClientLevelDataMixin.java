package com.xenoorigin.xenion.client.mixin;

import com.xenoorigin.xenion.client.Visuals;
import net.minecraft.client.ClientClockManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Time changer (26.3: time comes from world clocks). Only what this phone draws changes;
 * the server's time stays the same. The class name is kept so the mixin list stays shared.
 */
@Mixin(ClientClockManager.ClientClockInstance.class)
public abstract class ClientLevelDataMixin {
    @Inject(method = "totalTicks", at = @At("RETURN"), cancellable = true)
    private void aqualis$time(CallbackInfoReturnable<Long> cir) {
        long real = cir.getReturnValueJ();
        Visuals.realDayTime = real;
        long fixed = Visuals.fixedDayTime();
        if (fixed >= 0) cir.setReturnValue((real / 24000L) * 24000L + fixed);
    }
}
