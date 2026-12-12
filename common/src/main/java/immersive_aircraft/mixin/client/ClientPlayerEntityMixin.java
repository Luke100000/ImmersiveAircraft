package immersive_aircraft.mixin.client;

import com.mojang.authlib.GameProfile;
import immersive_aircraft.client.MouseFlight;
import immersive_aircraft.entity.VehicleEntity;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LocalPlayer.class)
public class ClientPlayerEntityMixin extends AbstractClientPlayer {
    public ClientPlayerEntityMixin(ClientLevel world, GameProfile profile) {
        super(world, profile);
    }

    @Inject(method = "getViewYRot", at = @At("HEAD"), cancellable = true)
    private void immersiveAircraft$mouseFlightYaw(float tickDelta, CallbackInfoReturnable<Float> cir) {
        // Pilots only: upstream gates this on the controlling passenger, and a passenger's view
        // must not inherit the aircraft yaw delta.
        if (getRootVehicle() instanceof VehicleEntity vehicle && vehicle.getControllingPassenger() == this) {
            if (MouseFlight.cameraOverridden(vehicle) && MouseFlight.lockToNose()) {
                // First person mouse flight: the camera looks along the nose, so the view
                // vector used for picking has to follow it too.
                cir.setReturnValue(vehicle.getViewYRot(tickDelta));
            } else {
                cir.setReturnValue(getYRot() + vehicle.getViewYRot(tickDelta) - vehicle.getYRot());
            }
        }
    }

    @Inject(method = "isCrouching()Z", at = @At("HEAD"), cancellable = true)
    public void ia$isCrouching(CallbackInfoReturnable<Boolean> cir) {
        if (getRootVehicle() instanceof VehicleEntity) {
            cir.setReturnValue(false);
        }
    }
}
