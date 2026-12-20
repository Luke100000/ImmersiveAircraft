package immersive_aircraft.item;

import net.minecraft.core.component.DataComponents;
import net.minecraft.core.cauldron.CauldronInteraction;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.level.block.LayeredCauldronBlock;
import net.minecraft.stats.Stats;

public class DyeableAircraftItem extends AircraftItem {
    public DyeableAircraftItem(Properties settings, AircraftConstructor constructor) {
        super(settings, constructor);

        // Washes the dye off an aircraft in a water cauldron (vanilla's dyed-item handler is private now).
        CauldronInteraction.WATER.map().put(this, (state, level, pos, player, hand, stack) -> {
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
}
