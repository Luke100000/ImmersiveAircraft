package immersive_aircraft.entity.bullet;

import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.projectile.arrow.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/**
 * Bolt fired by the heavy crossbow. It is an arrow with its own entity type, so it can use the mod's own texture
 * instead of the vanilla arrow texture.
 */
public class HeavyBolt extends Arrow {
    public HeavyBolt(EntityType<? extends Arrow> entityType, Level level) {
        super(entityType, level);
    }

    /** Sets the item this bolt drops when picked up; the crossbow passes its ammo here. */
    public void setAmmo(ItemStack ammo) {
        setPickupItemStack(ammo.copyWithCount(1));
    }
}
