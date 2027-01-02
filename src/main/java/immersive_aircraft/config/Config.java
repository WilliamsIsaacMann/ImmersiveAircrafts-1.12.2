package immersive_aircraft.config;

import immersive_aircraft.config.configEntries.BooleanConfigEntry;
import immersive_aircraft.config.configEntries.FloatConfigEntry;
import immersive_aircraft.config.configEntries.IntegerConfigEntry;

import java.util.HashMap;
import java.util.Map;

/**
 * 1:1 port of upstream Config fields and defaults, written to config/immersive_aircraft.json.
 */
public final class Config extends JsonConfig {
    public static final String MOD_ID = "immersive_aircraft";

    private static final Config INSTANCE = loadOrCreate(new Config(MOD_ID), Config.class);

    public Config() {
        super(MOD_ID);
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

    /** Whether the crash explosion breaks/destroys nearby blocks (default off). */
    @BooleanConfigEntry(false)
    public boolean enableCrashBlockDestruction = false;

    /** Whether the crash explosion spawns falling blocks / structural collapse debris (default off). */
    @BooleanConfigEntry(false)
    public boolean enableCrashFallingBlocks = false;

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

    /** Health restored per iron ingot used to repair an aircraft (0.25 = 4 ingots for a full repair). */
    @FloatConfigEntry(0.25f)
    public float ironIngotRepairAmount;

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

    public Map<String, Boolean> canEnter = mapOf(
            "minecraft:player", false,
            "#immersive_aircraft:water_animals", false
    );

    // The entity to spawn when triggering the bomb bay
    // The item also needs to be valid ammunition (e.g., set to 100)
    public Map<String, String> bombBayEntity = mapOf(
            "minecraft:egg", "minecraft:chicken"
    );

    @FloatConfigEntry(5.0f)
    public float rotaryCannonDamage;

    // The velocity also determines the arrow's damage
    @FloatConfigEntry(3.0f)
    public float heavyCrossBowVelocity;

    public Map<String, Integer> fuelList = mapOf(
            "minecraft:blaze_powder", 1200
    );

    // Fuel ticks per bucket (1000 mB), by fluid ID or #tag. Defaults to the bucket item's fuel value.
    public Map<String, Integer> fluidFuelList = new HashMap<>();

    public Map<String, Boolean> validDimensions = mapOf(
            "minecraft:overworld", true,
            "minecraft:the_nether", true,
            "minecraft:the_end", true
    );

    public Map<String, Integer> gunpowderAmmunition = mapOf(
            "minecraft:gunpowder", 100
    );

    public Map<String, Integer> arrowAmmunition = mapOf(
            "minecraft:arrow", 100,
            "minecraft:tipped_arrow", 100,
            "minecraft:spectral_arrow", 100
    );

    public Map<String, Integer> bombBayAmmunition = mapOf(
            "minecraft:tnt", 100
    );

    @SafeVarargs
    private static <V> Map<String, V> mapOf(Object... pairs) {
        Map<String, V> map = new HashMap<>();
        for (int i = 0; i < pairs.length; i += 2) {
            @SuppressWarnings("unchecked")
            String key = (String) pairs[i];
            @SuppressWarnings("unchecked")
            V value = (V) pairs[i + 1];
            map.put(key, value);
        }
        return map;
    }
}
