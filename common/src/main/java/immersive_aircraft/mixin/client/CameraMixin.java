package immersive_aircraft.mixin.client;

import com.mojang.math.Axis;
import immersive_aircraft.client.MouseFlight;
import immersive_aircraft.config.Config;
import immersive_aircraft.entity.VehicleEntity;
import immersive_aircraft.entity.misc.PassengerPositionDescriptor;
import net.minecraft.client.Camera;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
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
    /**
     * Third-person framing and mouse flight orientation.
     *
     * <p>The orientation has to be written <b>before</b> the position is computed, because
     * {@code move()} walks along the camera forward axis. Doing it in the TAIL injection keeps
     * this working on both loaders: NeoForge patches an extra {@code setRotation(yaw, pitch, roll)}
     * overload that its third-person branches call instead of {@code setRotation(yaw, pitch)},
     * so a redirect on the two-argument version alone silently misses every third-person frame
     * there.
     */
    @Inject(method = "setup", at = @At("TAIL"))
    public void ia$setup(BlockGetter area, Entity entity, boolean thirdPerson, boolean inverseView, float tickDelta, CallbackInfo ci) {
        if (thirdPerson && entity.getVehicle() instanceof VehicleEntity vehicle) {
            if (MouseFlight.cameraOverridden(vehicle)) {
                // Chase the reticle with the horizon level (no roll).
                // Vanilla handles the mirrored third-person view (F5 front) by turning the camera
                // around, and NeoForge instead negates the distance inside its own hook. Since the
                // position is recomputed from scratch here, the turn has to be reapplied by hand
                // so the front view still ends up in front of the aircraft.
                float yaw = MouseFlight.cameraYaw(tickDelta);
                float pitch = MouseFlight.cameraPitch(tickDelta);
                if (inverseView) {
                    yaw += 180.0f;
                    pitch = -pitch;
                }
                setRotation(yaw, pitch);

                // The camera starts at the vehicle and steps back along the line of sight, so the
                // vehicle always sits on that line, i.e. in the centre of the screen. move()'s
                // first argument is multiplied straight into the forward vector with no negation,
                // so stepping back means passing a negative zoom. 4.0 restores the distance
                // vanilla already stepped back; zoom * 1.8 is the extra pull-back.
                double zoom = vehicle.getZoom() * Config.getInstance().mouseFlightCameraDistance;
                setPosition(entity.getEyePosition(tickDelta));
                move((float) -getMaxZoom((float) (4.0 + zoom * 1.8)), (float) (1.0 + zoom * 0.25), 0.0f);
            } else {
                move((float) -getMaxZoom((float) vehicle.getZoom()), 0.0f, 0.0f);
            }
        } else if (!thirdPerson && entity.getRootVehicle() instanceof VehicleEntity vehicle) {
            Camera camera = (Camera) (Object) this;
            boolean mouseNose = MouseFlight.cameraOverridden(vehicle) && MouseFlight.lockToNose();
            if (mouseNose) {
                // Orientation only; the seat offset below still runs, because skipping it shifts
                // the whole model by roughly one eye height and the camera ends up inside the
                // hull. No roll is applied -- that would rotate the nose away from the airframe.
                setRotation(vehicle.getViewYRot(tickDelta), vehicle.getViewXRot(tickDelta));
            } else if (vehicle.adaptPlayerRotation) {
                setRotation(camera.getYRot(), camera.getXRot() + vehicle.getViewXRot(tickDelta));
                Quaternionf rotation = camera.rotation().mul(Axis.ZP.rotationDegrees(-vehicle.getRoll(tickDelta)));
                camera.getLookVector().set(0.0f, 0.0f, -1.0f).rotate(rotation);
                camera.getUpVector().set(0.0f, 1.0f, 0.0f).rotate(rotation);
                camera.getLeftVector().set(-1.0f, 0.0f, 0.0f).rotate(rotation);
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
            setPosition(camera.getPosition().add(offset.x(), offset.y() - eye, offset.z()));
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
