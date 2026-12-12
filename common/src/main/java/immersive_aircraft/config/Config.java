package immersive_aircraft.config;

import immersive_aircraft.Main;
import immersive_aircraft.config.configEntries.BooleanConfigEntry;
import immersive_aircraft.config.configEntries.FloatConfigEntry;
import immersive_aircraft.config.configEntries.IntegerConfigEntry;

import java.util.Map;

public final class Config extends JsonConfig {
    private static final Config INSTANCE = loadOrCreate(new Config(Main.MOD_ID), Config.class);

    public Config() {
        super("default");
    }

    public Config(String name) {
        super(name);
    }

    public static Config getInstance() {
        return INSTANCE;
    }


    // Crash configs
    @BooleanConfigEntry(true)
    public boolean enableDropsForNonPlayer = true;

    @BooleanConfigEntry(true)
    public boolean enableCrashExplosion;

    @BooleanConfigEntry(false)
    public boolean enableCrashBlockDestruction = false;

    @BooleanConfigEntry(false)
    public boolean enableCrashFire = false;

    @FloatConfigEntry(2.0F)
    public float crashExplosionRadius;

    @FloatConfigEntry(2.0f)
    public float crashDamage;

    @BooleanConfigEntry(true)
    public boolean preventKillThroughCrash;

    @IntegerConfigEntry(0)
    public int healthBarRow;

    @IntegerConfigEntry(30)
    public int damagePerHealthPoint;

    @BooleanConfigEntry(true)
    public boolean separateCamera = true;

    @BooleanConfigEntry(true)
    public boolean useThirdPersonByDefault = true;

    @BooleanConfigEntry(true)
    public boolean enableTrails = true;

    @FloatConfigEntry(192.0f)
    public float renderDistance;

    @FloatConfigEntry(1.0f)
    public float fuelConsumption;

    @FloatConfigEntry(1.0f)
    public float windClearWeather;

    @FloatConfigEntry(3.0f)
    public float windRainWeather;

    @FloatConfigEntry(3.0f)
    public float windThunderWeather;

    @FloatConfigEntry(0.025f)
    public float repairSpeed;

    @FloatConfigEntry(0.5f)
    public float repairExhaustion;

    @BooleanConfigEntry(true)
    public boolean collisionDamage;

    @FloatConfigEntry(40.0f)
    public float collisionDamageMultiplier;

    @BooleanConfigEntry(false)
    public boolean burnFuelInCreative;

    @BooleanConfigEntry(true)
    public boolean acceptVanillaFuel;

    @BooleanConfigEntry(true)
    public boolean useCustomKeybindSystem;

    @BooleanConfigEntry(true)
    public boolean showHotbarEngineGauge;

    @BooleanConfigEntry(false)
    public boolean weaponsAreDestructive;

    @BooleanConfigEntry(true)
    public boolean dropAircraft;

    @BooleanConfigEntry(true)
    public boolean dropInventory;

    @BooleanConfigEntry(false)
    public boolean dropUpgrades;

    @IntegerConfigEntry(0)
    public int regenerateHealthEveryNTicks;

    @BooleanConfigEntry(false)
    public boolean requireShiftForRepair;

    @BooleanConfigEntry(true)
    public boolean defaultCanEnter;

    // -- Mouse flight (fixed wing only, local pilot, airborne) ---------------------

    /** Master switch. With it off the control path is the original keyboard one. */
    @BooleanConfigEntry(false)
    public boolean mouseFlightControl;

    /** Reticle sensitivity multiplier (applied to the raw pixel delta). */
    @FloatConfigEntry(value = 0.5f, min = 0.1f, max = 4.0f)
    public float mouseFlightSensitivity;

    @BooleanConfigEntry(false)
    public boolean mouseFlightInvertPitch;

    /** Auto-level assist: wings level out once the reticle sits on the nose. */
    @BooleanConfigEntry(true)
    public boolean mouseFlightAssist;

    /** Third-person camera distance multiplier. */
    @FloatConfigEntry(value = 0.6f, min = 0.3f, max = 3.0f)
    public float mouseFlightCameraDistance;

    /** Damping coefficient lambda for the camera chasing the reticle (higher = snappier). */
    @FloatConfigEntry(value = 4.0f, min = 1.0f, max = 20.0f)
    public float mouseFlightCameraSmoothing;

    /** War Thunder style flight HUD in the top-left corner (THR / SPD / ALT / RALT). */
    @BooleanConfigEntry(false)
    public boolean showWtFlightHud;

    /** Afterburner (WEP) duration in seconds: the throttle may stay above 100% for this long. */
    @FloatConfigEntry(value = 60.0f, min = 5.0f, max = 600.0f)
    public float wepDurationSeconds;

    /** Afterburner cooldown in seconds: the throttle ceiling is forced back to 100% until it ends. */
    @FloatConfigEntry(value = 180.0f, min = 0.0f, max = 900.0f)
    public float wepCooldownSeconds;

    public Map<String, Boolean> canEnter = Map.of(
            "minecraft:player", false,
            "#immersive_aircraft:water_animals", false
    );

    // The entity to spawn when triggering the bomb bay
    // The item also needs to be valid ammunition (e.g., set to 100)
    public Map<String, String> bombBayEntity = Map.of(
            "minecraft:egg", "minecraft:chicken"
    );

    @FloatConfigEntry(5.0f)
    public float rotaryCannonDamage;

    // The velocity also determines the arrow's damage
    @FloatConfigEntry(3.0f)
    public float heavyCrossBowVelocity;

    public Map<String, Integer> fuelList = Map.of(
            "minecraft:blaze_powder", 1200
    );

    // Fuel ticks per bucket (1000 mB), by fluid ID or #tag. Defaults to the bucket item's fuel value.
    public Map<String, Integer> fluidFuelList = Map.of();

    public Map<String, Boolean> validDimensions = Map.of(
            "minecraft:overworld", true,
            "minecraft:the_nether", true,
            "minecraft:the_end", true
    );

    public Map<String, Integer> gunpowderAmmunition = Map.of(
            "minecraft:gunpowder", 100
    );

    public Map<String, Integer> arrowAmmunition = Map.of(
            "minecraft:arrow", 100,
            "minecraft:tipped_arrow", 100,
            "minecraft:spectral_arrow", 100
    );

    public Map<String, Integer> bombBayAmmunition = Map.of(
            "minecraft:tnt", 100
    );
}
