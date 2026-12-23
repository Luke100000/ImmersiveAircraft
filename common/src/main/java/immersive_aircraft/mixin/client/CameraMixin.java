package immersive_aircraft.mixin.client;

import com.mojang.math.Axis;
import immersive_aircraft.client.MouseFlight;
import immersive_aircraft.entity.VehicleEntity;
import immersive_aircraft.entity.misc.PassengerPositionDescriptor;
import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Camera.class)
public abstract class CameraMixin {
    @Inject(method = "update", at = @At("TAIL"))
    private void immersiveAircraft$updateVehicleCamera(DeltaTracker deltaTracker, CallbackInfo ci) {
        Minecraft minecraft = Minecraft.getInstance();
        Entity entity = minecraft.getCameraEntity();
        if (entity == null) {
            return;
        }
        Camera camera = (Camera) (Object) this;
        boolean thirdPerson = !minecraft.options.getCameraType().isFirstPerson();
        float tickDelta = camera.getCameraEntityPartialTicks(deltaTracker);
        if (thirdPerson && entity instanceof Player player && player.isLocalPlayer()
            && entity.getRootVehicle() instanceof VehicleEntity vehicle && MouseFlight.isEnabled(vehicle)) {
            setRotation(camera.yRot(), camera.xRot() + MouseFlight.getCameraPitchOffset(camera, tickDelta));
        }
        if (thirdPerson && entity.getVehicle() instanceof VehicleEntity vehicle) {
            move(-getMaxZoom((float) vehicle.getZoom()), 0.0f, 0.0f);
        } else if (!thirdPerson && entity.getRootVehicle() instanceof VehicleEntity vehicle) {
            if (entity instanceof Player player && player.isLocalPlayer() && MouseFlight.isEnabled(vehicle)) {
                setRotation(camera.yRot(), camera.xRot() + MouseFlight.getCameraPitchOffset(camera, tickDelta));
            } else if (vehicle.adaptPlayerRotation) {
                setRotation(camera.yRot(), camera.xRot() + vehicle.getViewXRot(tickDelta));
                Quaternionf rotation = camera.rotation().mul(Axis.ZP.rotationDegrees(-vehicle.getRoll(tickDelta)));
            }

            float eye = entity.getEyeHeight();
            Quaternionf vehicleRotation = new Quaternionf().rotationYXZ(
                    -vehicle.getViewYRot(tickDelta) * Mth.DEG_TO_RAD,
                    vehicle.getViewXRot(tickDelta) * Mth.DEG_TO_RAD,
                    vehicle.getRoll(tickDelta) * Mth.DEG_TO_RAD
            );

            Vector3f offset = new Vector3f(0.0f, eye, 0.0f);
            PassengerPositionDescriptor passengerPosition = vehicle.getPassengerPosition(entity);
            if (entity instanceof Player && passengerPosition != null) {
                Quaternionf seatRotation = new Quaternionf().rotationYXZ(
                        -passengerPosition.yaw(), passengerPosition.pitch(), passengerPosition.roll()
                );
                Vector3f seatOffset = new Vector3f(
                        passengerPosition.cameraOffsetX(),
                        passengerPosition.cameraOffsetY(),
                        passengerPosition.cameraOffsetZ()
                );
                offset.add(seatOffset.rotate(seatRotation));
            }

            offset.rotate(vehicleRotation);
            setPosition(camera.position().add(offset.x(), offset.y() - eye, offset.z()));
        }
    }

    @Shadow
    protected abstract void setRotation(float yaw, float pitch);

    @Shadow
    protected abstract void setPosition(Vec3 position);

    @Shadow
    protected abstract void move(float zoom, float dy, float dx);

    @Shadow
    protected abstract float getMaxZoom(float maxZoom);
}