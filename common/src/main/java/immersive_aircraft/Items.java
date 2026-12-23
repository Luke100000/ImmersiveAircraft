package immersive_aircraft;

import immersive_aircraft.cobalt.registration.Registration;
import immersive_aircraft.entity.*;
import immersive_aircraft.entity.misc.WeaponMount;
import immersive_aircraft.item.AircraftItem;
import immersive_aircraft.item.DyeableAircraftItem;
import immersive_aircraft.item.WeaponItem;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.LinkedList;
import java.util.List;
import java.util.function.Function;
import java.util.function.Supplier;

public interface Items {
    List<Supplier<Item>> items = new LinkedList<>();

    Supplier<Item> HULL = register("hull", p -> new Item(p.stacksTo(8)));
    Supplier<Item> ENGINE = register("engine", p -> new Item(p.stacksTo(8)));
    Supplier<Item> SAIL = register("sail", p -> new Item(p.stacksTo(8)));
    Supplier<Item> PROPELLER = register("propeller", p -> new Item(p.stacksTo(8)));
    Supplier<Item> BOILER = register("boiler", p -> new Item(p.stacksTo(8)));

    Supplier<Item> AIRSHIP = register("airship", p -> new DyeableAircraftItem(p.stacksTo(1), world -> new AirshipEntity(Entities.AIRSHIP.get(), world)));
    Supplier<Item> CARGO_AIRSHIP = register("cargo_airship", p -> new DyeableAircraftItem(p.stacksTo(1), world -> new CargoAirshipEntity(Entities.CARGO_AIRSHIP.get(), world)));
    Supplier<Item> WARSHIP = register("warship", p -> new DyeableAircraftItem(p.stacksTo(1), world -> new WarshipEntity(Entities.WARSHIP.get(), world)));
    Supplier<Item> BIPLANE = register("biplane", p -> new AircraftItem(p.stacksTo(1), world -> new BiplaneEntity(Entities.BIPLANE.get(), world)));
    Supplier<Item> GYRODYNE = register("gyrodyne", p -> new AircraftItem(p.stacksTo(1), world -> new GyrodyneEntity(Entities.GYRODYNE.get(), world)));
    Supplier<Item> QUADROCOPTER = register("quadrocopter", p -> new AircraftItem(p.stacksTo(1), world -> new QuadrocopterEntity(Entities.QUADROCOPTER.get(), world)));
    Supplier<Item> BAMBOO_HOPPER = register("bamboo_hopper", p -> new AircraftItem(p.stacksTo(1), world -> new BambooHopperEntity(Entities.BAMBOO_HOPPER.get(), world)));

    Supplier<Item> ROTARY_CANNON = register("rotary_cannon", p -> new WeaponItem(p.stacksTo(1), WeaponMount.Type.ROTATING));
    Supplier<Item> HEAVY_CROSSBOW = register("heavy_crossbow", p -> new WeaponItem(p.stacksTo(1), WeaponMount.Type.FRONT));
    Supplier<Item> TELESCOPE = register("telescope", p -> new WeaponItem(p.stacksTo(1), WeaponMount.Type.ROTATING));
    Supplier<Item> BOMB_BAY = register("bomb_bay", p -> new WeaponItem(p.stacksTo(1), WeaponMount.Type.DROP));

    Supplier<Item> ENHANCED_PROPELLER = register("enhanced_propeller", p -> new Item(p.stacksTo(8)));
    Supplier<Item> ECO_ENGINE = register("eco_engine", p -> new Item(p.stacksTo(8)));
    Supplier<Item> NETHER_ENGINE = register("nether_engine", p -> new Item(p.stacksTo(8)));
    Supplier<Item> STEEL_BOILER = register("steel_boiler", p -> new Item(p.stacksTo(8)));
    Supplier<Item> INDUSTRIAL_GEARS = register("industrial_gears", p -> new Item(p.stacksTo(8)));
    Supplier<Item> STURDY_PIPES = register("sturdy_pipes", p -> new Item(p.stacksTo(8)));
    Supplier<Item> GYROSCOPE = register("gyroscope", p -> new Item(p.stacksTo(8)));
    Supplier<Item> GYROSCOPE_HUD = register("gyroscope_hud", p -> new Item(p.stacksTo(8)));
    Supplier<Item> GYROSCOPE_DIALS = register("gyroscope_dials", p -> new Item(p.stacksTo(8)));
    Supplier<Item> HULL_REINFORCEMENT = register("hull_reinforcement", p -> new Item(p.stacksTo(8)));
    Supplier<Item> IMPROVED_LANDING_GEAR = register("improved_landing_gear", p -> new Item(p.stacksTo(8)));

    static Supplier<Item> register(String name, Function<Item.Properties, Item> item) {
        ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, Main.locate(name));
        Supplier<Item> register = Registration.register(BuiltInRegistries.ITEM, key.identifier(), () -> item.apply(new Item.Properties().setId(key)));
        items.add(register);
        return register;
    }

    static void bootstrap() {
    }

    public static List<ItemStack> getSortedItems() {
        return items.stream().map(i -> i.get().getDefaultInstance()).toList();
    }
}
