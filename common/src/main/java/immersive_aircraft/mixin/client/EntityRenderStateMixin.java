package immersive_aircraft.mixin.client;

import immersive_aircraft.client.render.VehicleTiltAccess;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(EntityRenderState.class)
public abstract class EntityRenderStateMixin implements VehicleTiltAccess {
    @Unique
    private VehicleTiltAccess.Tilt immersiveAircraft$vehicleTilt;

    @Override
    public VehicleTiltAccess.Tilt immersiveAircraft$getVehicleTilt() {
        return immersiveAircraft$vehicleTilt;
    }

    @Override
    public void immersiveAircraft$setVehicleTilt(VehicleTiltAccess.Tilt tilt) {
        this.immersiveAircraft$vehicleTilt = tilt;
    }
}
