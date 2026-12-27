package immersive_aircraft.mixin;

import com.llamalad7.mixinextras.sugar.Local;
import immersive_aircraft.entity.VehicleEntity;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Mixin(ServerGamePacketListenerImpl.class)
public class ServerGamePacketListenerImplMixin {
    @ModifyArg(method = "handleInteract", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/server/level/ServerPlayer;isWithinEntityInteractionRange(Lnet/minecraft/world/phys/AABB;D)Z"), index = 0)
    private AABB immersiveAircraft$getInteractionBoundingBox(AABB bounds, @Local Entity entity) {
        if (entity instanceof VehicleEntity vehicle) {
            return vehicle.getBoundingBoxForCulling();
        }
        return bounds;
    }

    @ModifyArg(method = "handleAttack", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/server/level/ServerPlayer;isWithinAttackRange(Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/phys/AABB;D)Z"), index = 1)
    private AABB immersiveAircraft$getAttackBoundingBox(AABB bounds, @Local Entity entity) {
        return immersiveAircraft$getInteractionBoundingBox(bounds, entity);
    }
}
