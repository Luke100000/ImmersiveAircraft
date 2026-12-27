package immersive_aircraft.mixin;

import com.llamalad7.mixinextras.sugar.Local;
import immersive_aircraft.entity.InventoryVehicleEntity;
import immersive_aircraft.entity.PassengerPosture;
import immersive_aircraft.entity.VehicleEntity;
import immersive_aircraft.entity.misc.PassengerPositionDescriptor;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = Player.class, priority = 1100)
public abstract class PlayerEntityMixin extends Entity {
    public PlayerEntityMixin(EntityType<?> type, Level world) {
        super(type, world);
    }

    // the client checks this before sending a right click, outer hitboxes would be ignored
    @ModifyArg(method = "isWithinEntityInteractionRange(Lnet/minecraft/world/entity/Entity;D)Z", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/player/Player;isWithinEntityInteractionRange(Lnet/minecraft/world/phys/AABB;D)Z"), index = 0)
    private AABB immersive_aircraft$getInteractionBoundingBox(AABB bounds, @Local(argsOnly = true) Entity entity) {
        return entity instanceof VehicleEntity vehicle ? vehicle.getBoundingBoxForCulling() : bounds;
    }

    @Inject(method = "wantsToStopRiding", at = @At("HEAD"), cancellable = true)
    void shouldDismountInjection(CallbackInfoReturnable<Boolean> cir) {
        if (this.getRootVehicle() instanceof VehicleEntity) {
            cir.setReturnValue(false);
        }
    }

    @ModifyArg(method = "updatePlayerPose()V", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/player/Player;setPose(Lnet/minecraft/world/entity/Pose;)V"))
    private Pose updatePassengerPose(Pose pose) {
        if (getVehicle() instanceof VehicleEntity vehicle && (pose == Pose.STANDING || pose == Pose.CROUCHING)) {
            PassengerPositionDescriptor position = vehicle.getPassengerPosition(this);
            return position != null && position.posture() == PassengerPosture.CROUCHING ? Pose.CROUCHING : Pose.STANDING;
        }
        return pose;
    }

    @Inject(method = "isScoping()Z", at = @At("HEAD"), cancellable = true)
    void isScopingInjection(CallbackInfoReturnable<Boolean> cir) {
        if (this.getRootVehicle() instanceof InventoryVehicleEntity vehicle && vehicle.isScoping(this)) {
            cir.setReturnValue(true);
        }
    }

    @Inject(method = "getDestroySpeed", at = @At("RETURN"), cancellable = true)
    public void immersive_aircraft$getDestroySpeed(CallbackInfoReturnable<Float> cir) {
        if (this.getRootVehicle() instanceof VehicleEntity) {
            cir.setReturnValue(cir.getReturnValueF() * 5.0f);
        }
    }
}
