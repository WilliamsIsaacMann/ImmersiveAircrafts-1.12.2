package immersive_aircraft.item;

import immersive_aircraft.item.upgrade.VehicleStat;
import immersive_aircraft.item.upgrade.VehicleUpgrade;
import immersive_aircraft.item.upgrade.VehicleUpgradeRegistry;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.text.Style;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.util.text.TextFormatting;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Shared tooltip text helpers for all Immersive Aircraft items.
 *
 * <p>Upstream renders {@code <item>.description} in italic gray on
 * {@code DescriptionItem} subclasses (weapons and vehicles). In 1.12.2 we extend
 * this to every mod item (including upgrades and backported ingredients) and
 * additionally display the exact stat deltas loaded from
 * {@code data/immersive_aircraft/aircraft_upgrades/*.json} using the upstream
 * {@code immersive_aircraft.upgrade.*} translation keys. All stat lines are
 * derived from the real loaded upgrade data, never hardcoded per item, so the
 * tooltip always matches actual in-game behaviour.</p>
 */
public final class ItemTooltips {
    public static final Style GRAY = new Style().setColor(TextFormatting.GRAY);
    public static final Style GRAY_ITALIC = new Style().setColor(TextFormatting.GRAY).setItalic(true);

    /** Deterministic display order for the nine upgrade stats defined in en_us.lang. */
    public static final List<String> STAT_ORDER = Arrays.asList(
            "engineSpeed", "fuel", "friction", "acceleration", "durability",
            "wind", "stabilizer", "dials", "hud");

    private ItemTooltips() {}

    /** 1.12.2 Item.getTranslationKey() already prepends "item." or "tile.". */
    public static String descriptionKey(Item item) {
        return item.getTranslationKey() + ".description";
    }

    /** Gray "Aircraft Upgrade" category line, matching upstream item.weapon. */
    public static void appendUpgradeCategory(ItemStack stack, List<String> tooltip) {
        if (VehicleUpgradeRegistry.INSTANCE.hasUpgrade(stack.getItem())) {
            tooltip.add(new TextComponentTranslation("item.immersive_aircraft.item.upgrade")
                    .setStyle(GRAY).getFormattedText());
        }
    }

    /** Signed whole-number percentage for an upgrade stat delta (0.3 -> "+30"). */
    public static String percent(float value) {
        return String.format(Locale.ROOT, "%+.0f", value * 100.0f);
    }

    /** Formats one stat delta using the upstream immersive_aircraft.upgrade.* keys. */
    public static String formatStat(String statName, float value) {
        String key = "immersive_aircraft.upgrade." + statName.toLowerCase(Locale.ROOT);
        if ("dials".equals(statName) || "hud".equals(statName)) {
            return new TextComponentTranslation(key).setStyle(GRAY).getFormattedText();
        }
        return new TextComponentTranslation(key, percent(value)).setStyle(GRAY).getFormattedText();
    }

    /** Adds every nonzero stat of a registered upgrade in deterministic order. */
    public static void appendUpgradeStats(ItemStack stack, List<String> tooltip) {
        VehicleUpgrade upgrade = VehicleUpgradeRegistry.INSTANCE.getUpgrade(stack.getItem());
        if (upgrade == null) return;
        for (String name : STAT_ORDER) {
            VehicleStat stat = VehicleStat.STATS.get(name);
            if (stat == null) continue;
            Float value = upgrade.getAll().get(stat);
            if (value != null && value != 0.0f) {
                tooltip.add(formatStat(name, value));
            }
        }
        for (Map.Entry<VehicleStat, Float> entry : upgrade.getAll().entrySet()) {
            String name = entry.getKey().name();
            if (!STAT_ORDER.contains(name) && entry.getValue() != 0.0f) {
                tooltip.add(formatStat(name, entry.getValue()));
            }
        }
    }
}
