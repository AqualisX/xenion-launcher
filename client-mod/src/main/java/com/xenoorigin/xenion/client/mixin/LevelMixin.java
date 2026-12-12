package com.xenoorigin.xenion.client.mixin;

import com.xenoorigin.xenion.client.AqualisConfig;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Weather changer: clear, rain or a storm drawn on this phone (the server's weather is unchanged). */
@Mixin(Level.class)
public abstract class LevelMixin {
    @Inject(method = "getRainLevel", at = @At("HEAD"), cancellable = true)
    private void aqualis$rain(float partialTick, CallbackInfoReturnable<Float> cir) {
        if (AqualisConfig.on("clear_weather") && (Object) this instanceof ClientLevel) cir.setReturnValue(mode().equals("clear") ? 0f : 1f);
    }

    @Inject(method = "getThunderLevel", at = @At("HEAD"), cancellable = true)
    private void aqualis$thunder(float partialTick, CallbackInfoReturnable<Float> cir) {
        if (AqualisConfig.on("clear_weather") && (Object) this instanceof ClientLevel) cir.setReturnValue(mode().equals("thunder") ? 1f : 0f);
    }

    private static String mode() { return AqualisConfig.str("weather_mode", "clear"); }
}
