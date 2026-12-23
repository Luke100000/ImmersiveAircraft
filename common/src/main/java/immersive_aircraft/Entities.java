package immersive_aircraft;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;

import immersive_aircraft.cobalt.registration.Registration;
import immersive_aircraft.entity.*;
import immersive_aircraft.entity.bullet.BulletEntity;
import immersive_aircraft.entity.bullet.HeavyBolt;
import immersive_aircraft.entity.bullet.TinyTNT;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.projectile.arrow.Arrow;

import java.util.function.Supplier;

public interface Entities {
    Supplier<EntityType<GyrodyneEntity>> GYRODYNE = register("gyrodyne", EntityType.Builder
            .of(GyrodyneEntity::new, MobCategory.MISC)
            .sized(1.3f, 0.6f)
            .clientTrackingRange(12)
    );

    Supplier<EntityType<BiplaneEntity>> BIPLANE = register("biplane", EntityType.Builder
            .of(BiplaneEntity::new, MobCategory.MISC)
            .sized(1.75f, 0.85f)
            .clientTrackingRange(12)
    );

    Supplier<EntityType<AirshipEntity>> AIRSHIP = register("airship", EntityType.Builder
            .of(AirshipEntity::new, MobCategory.MISC)
            .sized(1.5f, 3.0f)
            .clientTrackingRange(12)
    );

    Supplier<EntityType<CargoAirshipEntity>> CARGO_AIRSHIP = register("cargo_airship", EntityType.Builder
            .of(CargoAirshipEntity::new, MobCategory.MISC)
            .sized(1.75f, 3.0f)
            .clientTrackingRange(12)
    );

    Supplier<EntityType<WarshipEntity>> WARSHIP = register("warship", EntityType.Builder
            .of(WarshipEntity::new, MobCategory.MISC)
            .sized(5.0f, 6.5f)
            .clientTrackingRange(16)
    );

    Supplier<EntityType<QuadrocopterEntity>> QUADROCOPTER = register("quadrocopter", EntityType.Builder
            .of(QuadrocopterEntity::new, MobCategory.MISC)
            .sized(1.5f, 0.5f)
            .clientTrackingRange(10)
    );

    Supplier<EntityType<BambooHopperEntity>> BAMBOO_HOPPER = register("bamboo_hopper", EntityType.Builder
            .of(BambooHopperEntity::new, MobCategory.MISC)
            .sized(3.0f, 1.5f)
            .clientTrackingRange(14)
    );

    Supplier<EntityType<BulletEntity>> BULLET = register("bullet", EntityType.Builder
            .of(BulletEntity::new, MobCategory.MISC)
            .sized(0.25f, 0.25f)
            .clientTrackingRange(10)
            .updateInterval(10)
            .fireImmune()
    );

    Supplier<EntityType<Arrow>> HEAVY_BOLT = register("heavy_bolt", EntityType.Builder
            .<Arrow>of(HeavyBolt::new, MobCategory.MISC)
            .sized(0.5f, 0.5f)
            .clientTrackingRange(4)
            .updateInterval(20)
    );

    Supplier<EntityType<TinyTNT>> TINY_TNT = register("tiny_tnt", EntityType.Builder
            .of(TinyTNT::new, MobCategory.MISC)
            .sized(0.375f, 0.375f)
            .clientTrackingRange(10)
            .updateInterval(10)
            .fireImmune()
    );

    static void bootstrap() {

    }

    static <T extends Entity> Supplier<EntityType<T>> register(String name, EntityType.Builder<T> builder) {
        Identifier id = Main.locate(name);
        return Registration.register(BuiltInRegistries.ENTITY_TYPE, id, () -> builder.build(ResourceKey.create(Registries.ENTITY_TYPE, id)));
    }
}
