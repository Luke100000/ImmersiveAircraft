package immersive_aircraft.item;

import net.minecraft.core.component.DataComponents;
import net.minecraft.core.cauldron.CauldronInteraction;
import net.minecraft.core.cauldron.CauldronInteractions;
import net.minecraft.world.item.Item;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.level.block.LayeredCauldronBlock;
import net.minecraft.stats.Stats;

public class DyeableAircraftItem extends AircraftItem {
    public DyeableAircraftItem(Properties settings, AircraftConstructor constructor) {
        super(settings, constructor);

        // Washes the dye off an aircraft in a water cauldron (vanilla's dyed-item handler is private now).
        registerWashing(CauldronInteractions.WATER, this, (state, level, pos, player, hand, stack) -> {
            if (!stack.has(DataComponents.DYED_COLOR)) {
                return InteractionResult.PASS;
            }
            if (!level.isClientSide()) {
                stack.remove(DataComponents.DYED_COLOR);
                player.awardStat(Stats.CLEAN_ARMOR);
                LayeredCauldronBlock.lowerFillLevel(state, level, pos);
            }
            return InteractionResult.SUCCESS;
        });
    }

    // The cauldron dispatcher's put() is package-private in 26.2, so it is reached reflectively.
    private static void registerWashing(CauldronInteraction.Dispatcher dispatcher, Item item, CauldronInteraction interaction) {
        try {
            java.lang.reflect.Method put = CauldronInteraction.Dispatcher.class.getDeclaredMethod("put", Item.class, CauldronInteraction.class);
            put.setAccessible(true);
            put.invoke(dispatcher, item, interaction);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("Could not register cauldron washing for aircraft", e);
        }
    }
}
