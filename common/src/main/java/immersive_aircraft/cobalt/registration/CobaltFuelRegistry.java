package immersive_aircraft.cobalt.registration;

import net.minecraft.core.component.DataComponents;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CookingFuel;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;

import java.util.Optional;

public abstract class CobaltFuelRegistry {
    public static CobaltFuelRegistry INSTANCE = null;

    private static volatile MinecraftServer server;

    public static void setServer(MinecraftServer value) {
        server = value;
    }

    public int get(ItemStack stack) {
        CookingFuel fuel = stack.get(DataComponents.COOKING_FUEL);
        if (fuel == null) {
            return 0;
        }
        // Burn times are resolved from server data, elsewhere we only know that the item is a fuel
        MinecraftServer current = server;
        if (current == null || !current.isSameThread()) {
            return 1;
        }
        // Without a block in the context this is the burn time of a regular furnace
        LootParams params = new LootParams.Builder(current.overworld()).create(LootContextParamSets.EMPTY);
        return fuel.burnTime().get(new LootContext.Builder(params).create(Optional.empty()), 0);
    }

    public abstract int getFluidFuelTime(ItemStack stack);

    // Drain exactly one bucket, retaining the updated container in its inventory slot.
    public abstract int refuelFluid(Container inventory, int slot);
}
