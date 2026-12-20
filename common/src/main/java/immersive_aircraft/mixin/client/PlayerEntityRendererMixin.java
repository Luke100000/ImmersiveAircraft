package immersive_aircraft.mixin.client;

import immersive_aircraft.entity.PassengerPosture;
import immersive_aircraft.entity.VehicleEntity;
import immersive_aircraft.entity.misc.PassengerPositionDescriptor;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.entity.state.PlayerRenderState;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(net.minecraft.client.renderer.entity.player.PlayerRenderer.class)
public abstract class PlayerEntityRendererMixin {
    /**
     * Sets the sitting/crouching pose of a passenger from its seat, the same way the model used to be posed directly.
     */
    @Inject(method = "extractRenderState(Lnet/minecraft/client/player/AbstractClientPlayer;Lnet/minecraft/client/renderer/entity/state/PlayerRenderState;F)V", at = @At("TAIL"))
    private void immersiveAircraft$extractPassengerPose(AbstractClientPlayer player, PlayerRenderState state, float partialTick, CallbackInfo ci) {
        if (player.getVehicle() instanceof VehicleEntity vehicle) {
            PassengerPositionDescriptor position = vehicle.getPassengerPosition(player);
            PassengerPosture posture = position == null ? PassengerPosture.SEATED : position.posture();
            state.isPassenger = posture == PassengerPosture.SEATED;
            state.isCrouching = posture == PassengerPosture.CROUCHING;
            state.passengerOffset = state.isCrouching ? new Vec3(0.0, -0.125 * player.getScale(), 0.0) : Vec3.ZERO;
        }
    }
}
