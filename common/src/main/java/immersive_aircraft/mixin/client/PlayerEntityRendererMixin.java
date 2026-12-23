package immersive_aircraft.mixin.client;

import immersive_aircraft.entity.PassengerPosture;
import immersive_aircraft.entity.VehicleEntity;
import immersive_aircraft.entity.misc.PassengerPositionDescriptor;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.world.entity.Avatar;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(AvatarRenderer.class)
public abstract class PlayerEntityRendererMixin {
    /**
     * Sets the sitting/crouching pose of a passenger from its seat, the same way the model used to be posed directly.
     */
    @Inject(method = "extractRenderState(Lnet/minecraft/world/entity/Avatar;Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;F)V", at = @At("TAIL"))
    private void immersiveAircraft$extractPassengerPose(Avatar avatar, AvatarRenderState state, float partialTick, CallbackInfo ci) {
        if (avatar.getVehicle() instanceof VehicleEntity vehicle) {
            PassengerPositionDescriptor position = vehicle.getPassengerPosition(avatar);
            PassengerPosture posture = position == null ? PassengerPosture.SEATED : position.posture();
            state.isPassenger = posture == PassengerPosture.SEATED;
            state.isCrouching = posture == PassengerPosture.CROUCHING;
            state.passengerOffset = state.isCrouching ? new Vec3(0.0, -0.125 * avatar.getScale(), 0.0) : Vec3.ZERO;
        }
    }
}
