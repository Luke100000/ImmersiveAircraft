package immersive_aircraft.mixin.client;

import immersive_aircraft.client.MouseFlight;
import net.minecraft.client.MouseHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Cancels the vanilla mouse look while mouse flight is in charge, so the raw mouse delta only
 * drives the reticle. Free look and every other situation are left untouched.
 */
@Mixin(MouseHandler.class)
public class MouseHandlerMixin {

    @Inject(method = "turnPlayer", at = @At("HEAD"), cancellable = true)
    private void immersiveAircraft$turnPlayer(double sensitivity, CallbackInfo ci) {
        if (MouseFlight.shouldCancelTurn()) {
            ci.cancel();
        }
    }
}
