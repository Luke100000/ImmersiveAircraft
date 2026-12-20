package immersive_aircraft.fabric.cobalt.registration;

import immersive_aircraft.cobalt.registration.CobaltFuelRegistry;
import immersive_aircraft.util.Utils;
import net.fabricmc.fabric.api.item.v1.FabricItemStack;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.transfer.v1.context.ContainerItemContext;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidConstants;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidStorage;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidVariant;
import net.fabricmc.fabric.api.transfer.v1.item.InventoryStorage;
import net.fabricmc.fabric.api.transfer.v1.storage.Storage;
import net.fabricmc.fabric.api.transfer.v1.transaction.Transaction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;

public class CobaltFuelRegistryImpl extends CobaltFuelRegistry {
    private static MinecraftServer server;

    public CobaltFuelRegistryImpl() {
        INSTANCE = this;
        ServerLifecycleEvents.SERVER_STARTED.register(started -> server = started);
        ServerLifecycleEvents.SERVER_STOPPED.register(stopped -> server = null);
    }

    @Override
    public int get(ItemStack stack) {
        // Vanilla fuel times are provided by the running server's fuel table (absent on a remote-only client).
        return server == null ? 0 : server.fuelValues().burnDuration(stack);
    }

    @Override
    public ItemStack getCraftingRemainingItem(ItemStack stack) {
        return ((FabricItemStack) (Object) stack).getRecipeRemainder();
    }

    @Override
    public int getFluidFuelTime(ItemStack stack) {
        return refuelFluid(stack.copy(), ContainerItemContext.withConstant(stack), true);
    }

    @Override
    public int refuelFluid(Container inventory, int slot) {
        int time = refuelFluid(inventory.getItem(slot), ContainerItemContext.ofSingleSlot(InventoryStorage.of(inventory, null).getSlot(slot)), false);
        if (time > 0) {
            inventory.setChanged();
        }
        return time;
    }

    private int refuelFluid(ItemStack stack, ContainerItemContext context, boolean simulate) {
        Storage<FluidVariant> storage = FluidStorage.ITEM.find(stack, context);
        if (storage == null) {
            return 0;
        }
        for (var view : storage.nonEmptyViews()) {
            FluidVariant fluid = view.getResource();
            int time = Utils.getFluidFuelTime(fluid.getFluid());
            if (time > 0) {
                try (Transaction transaction = Transaction.openNested(Transaction.getCurrentUnsafe())) {
                    if (storage.extract(fluid, FluidConstants.BUCKET, transaction) == FluidConstants.BUCKET) {
                        if (!simulate) {
                            transaction.commit();
                        }
                        return time;
                    }
                }
            }
        }
        return 0;
    }
}
