package immersive_aircraft;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.stats.StatBase;
import net.minecraft.util.text.TextComponentTranslation;

/**
 * Custom statistics, matching the five upstream stat names.
 * 1.12.2 registers stats via {@link StatBase#registerStat()} instead of the
 * modern CUSTOM_STAT registry + StatFormatter.
 */
public final class AircraftStats {
    public static StatBase DISTANCE_TOTAL;
    public static StatBase TIME_IN_AIRCRAFT;
    public static StatBase FUEL_BURNED;
    public static StatBase DAMAGE_RECEIVED;
    public static StatBase CRASHES;

    private static boolean registered;

    private AircraftStats() {
    }

    public static void bootstrap() {
        if (registered) return;
        registered = true;
        DISTANCE_TOTAL = makeCustomStat("distance_total");
        TIME_IN_AIRCRAFT = makeCustomStat("time_in_aircraft");
        FUEL_BURNED = makeCustomStat("fuel_burned");
        DAMAGE_RECEIVED = makeCustomStat("damage_received");
        CRASHES = makeCustomStat("crashes");
    }

    private static StatBase makeCustomStat(String key) {
        String id = "stat." + Main.MOD_ID + "." + key;
        return new StatBase(id, new TextComponentTranslation(id)).registerStat();
    }

    public static void award(EntityPlayer player, StatBase stat, int amount) {
        if (stat == null || player == null || amount <= 0) return;
        if (player instanceof EntityPlayerMP) {
            player.addStat(stat, amount);
        }
    }
}
