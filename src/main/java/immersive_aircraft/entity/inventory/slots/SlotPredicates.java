package immersive_aircraft.entity.inventory.slots;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import immersive_aircraft.item.upgrade.VehicleUpgradeRegistry;
import net.minecraft.init.Blocks;
import net.minecraft.item.Item;
import net.minecraft.item.ItemBanner;
import net.minecraft.item.ItemDye;
import net.minecraft.item.ItemFirework;
import net.minecraft.item.ItemStack;
import net.minecraftforge.oredict.OreDictionary;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.HashSet;
import java.util.Set;
import java.util.function.Predicate;

/**
 * Server-side slot predicates built from the 1.12.2 item registry, OreDictionary,
 * the upstream item tag JSONs, and VehicleUpgradeRegistry (no modern DataComponents).
 */
public final class SlotPredicates {
    private static final Set<String> WEAPON_ITEMS = loadTag("weapons");
    private static final Set<String> UPGRADE_ITEMS = loadTag("upgrades");

    private SlotPredicates() {
    }

    private static Set<String> loadTag(String name) {
        String path = "/data/immersive_aircraft/tags/item/" + name + ".json";
        try (InputStream in = SlotPredicates.class.getResourceAsStream(path)) {
            if (in == null) return Collections.emptySet();
            JsonObject json = new JsonParser().parse(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
            Set<String> ids = new HashSet<>();
            JsonArray values = json.getAsJsonArray("values");
            if (values != null) {
                for (JsonElement element : values) {
                    ids.add(element.getAsString());
                }
            }
            return Collections.unmodifiableSet(ids);
        } catch (Exception e) {
            return Collections.emptySet();
        }
    }

    public static String identifier(ItemStack stack) {
        if (stack == null || stack.isEmpty() || stack.getItem().getRegistryName() == null) {
            return "";
        }
        return stack.getItem().getRegistryName().toString();
    }

    public static Predicate<ItemStack> forType(String type) {
        if ("weapon".equals(type)) {
            return SlotPredicates::isWeapon;
        }
        if ("upgrade".equals(type)) {
            return SlotPredicates::isUpgrade;
        }
        if ("booster".equals(type)) {
            return stack -> stack != null && !stack.isEmpty() && stack.getItem() instanceof ItemFirework;
        }
        if ("banner".equals(type)) {
            return stack -> stack != null && !stack.isEmpty() && stack.getItem() instanceof ItemBanner;
        }
        if ("dye".equals(type)) {
            return stack -> stack != null && !stack.isEmpty() && stack.getItem() instanceof ItemDye;
        }
        if ("torch".equals(type)) {
            return SlotPredicates::isTorch;
        }
        return stack -> true;
    }

    /** Accepts vanilla torches by item identity, registry name or OreDictionary torch entry. */
    public static boolean isTorch(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return false;
        return stack.getItem() == Item.getItemFromBlock(Blocks.TORCH)
                || matchesId(stack, "minecraft:torch")
                || OreDictionary.itemMatches(new ItemStack(Blocks.TORCH), stack, false);
    }

    public static boolean isWeapon(ItemStack stack) {
        return stack != null && !stack.isEmpty() && WEAPON_ITEMS.contains(identifier(stack));
    }

    public static boolean isUpgrade(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return false;
        return UPGRADE_ITEMS.contains(identifier(stack))
                || VehicleUpgradeRegistry.INSTANCE.hasUpgrade(stack.getItem());
    }

    public static boolean matchesId(ItemStack stack, String id) {
        if (stack == null || stack.isEmpty() || id == null) return false;
        if (id.startsWith("#")) {
            String ore = id.substring(1);
            for (ItemStack oreStack : OreDictionary.getOres(ore)) {
                if (OreDictionary.itemMatches(oreStack, stack, false)) {
                    return true;
                }
            }
            return false;
        }
        return id.equals(identifier(stack));
    }
}
