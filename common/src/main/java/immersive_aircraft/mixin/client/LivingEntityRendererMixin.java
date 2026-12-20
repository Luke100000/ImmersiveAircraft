package immersive_aircraft.mixin.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import immersive_aircraft.client.render.VehicleTiltAccess;
import immersive_aircraft.entity.PassengerPosture;
import immersive_aircraft.entity.VehicleEntity;
import immersive_aircraft.entity.misc.PassengerPositionDescriptor;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LivingEntityRenderer.class)
public class LivingEntityRendererMixin {
    /** Samples the vehicle's pose for this frame, so that the rotation can be applied during rendering. */
    @Inject(method = "extractRenderState(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/client/renderer/entity/state/LivingEntityRenderState;F)V", at = @At("TAIL"))
    private void immersiveAircraft$extractVehicleTilt(LivingEntity entity, LivingEntityRenderState state, float partialTick, CallbackInfo ci) {
        VehicleTiltAccess access = (VehicleTiltAccess) state;
        if (entity.getVehicle() instanceof VehicleEntity vehicle) {
            PassengerPositionDescriptor position = vehicle.getPassengerPosition(entity);
            float pivot = 0.0f;
            float pitch = 0.0f;
            float roll = 0.0f;
            if (position != null) {
                pivot = position.posture() == PassengerPosture.SEATED ? 0.6f : 0.0f;
                pitch = position.pitch();
                roll = position.roll();
            }
            access.immersiveAircraft$setVehicleTilt(new VehicleTiltAccess.Tilt(
                    vehicle.getViewYRot(partialTick), vehicle.getViewXRot(partialTick), vehicle.getRoll(partialTick), pivot, pitch, roll));
        } else {
            access.immersiveAircraft$setVehicleTilt(null);
        }
    }

    @Inject(method = "setupRotations(Lnet/minecraft/client/renderer/entity/state/LivingEntityRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;FF)V", at = @At("TAIL"))
    private void immersiveAircraft$applyVehicleTilt(LivingEntityRenderState state, PoseStack poseStack, float bodyRot, float scale, CallbackInfo ci) {
        VehicleTiltAccess.Tilt tilt = ((VehicleTiltAccess) state).immersiveAircraft$getVehicleTilt();
        if (tilt != null) {
            // Tilt in vehicle axes even when the passenger faces sideways.
            float relativeYaw = bodyRot - tilt.viewYRot();
            poseStack.mulPose(Axis.YP.rotationDegrees(relativeYaw));
            poseStack.mulPose(Axis.XP.rotationDegrees(-tilt.viewXRot()));
            poseStack.mulPose(Axis.ZP.rotationDegrees(-tilt.roll()));
            poseStack.mulPose(Axis.YP.rotationDegrees(-relativeYaw));

            poseStack.translate(0.0f, tilt.pivot(), 0.0f);
            poseStack.mulPose(Axis.XP.rotation(-tilt.pitch()));
            poseStack.mulPose(Axis.ZP.rotation(-tilt.passengerRoll()));
            poseStack.translate(0.0f, -tilt.pivot(), 0.0f);
        }
    }
}
