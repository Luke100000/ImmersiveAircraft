package immersive_aircraft.client.render;

import org.jetbrains.annotations.Nullable;

/**
 * Implemented on every render state (through a mixin) so the vehicle pose sampled during state extraction
 * can be read back when the model is set up. Null when the entity is not riding a vehicle.
 */
public interface VehicleTiltAccess {
    /**
     * @param viewYRot      the vehicle's yaw at the partial tick
     * @param viewXRot      the vehicle's pitch at the partial tick
     * @param roll          the vehicle's roll at the partial tick
     * @param pivot         height of the rotation pivot for the passenger
     * @param pitch         passenger seat pitch
     * @param passengerRoll passenger seat roll
     */
    record Tilt(float viewYRot, float viewXRot, float roll, float pivot, float pitch, float passengerRoll) {
    }

    @Nullable
    Tilt immersiveAircraft$getVehicleTilt();

    void immersiveAircraft$setVehicleTilt(@Nullable Tilt tilt);
}
