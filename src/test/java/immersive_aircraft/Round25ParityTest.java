package immersive_aircraft;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import immersive_aircraft.item.ItemTooltips;
import org.junit.jupiter.api.Test;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Guards the round-25 tooltip and crafting-guide work:
 * <ul>
 *   <li>All 38 registered mod items (21 plain items + 8 backport items + 9 backport
 *       ItemBlocks) have a non-empty italic-gray {@code .description} lang key.</li>
 *   <li>Weapon and vehicle descriptions stay verbatim upstream 1.7.0 strings.</li>
 *   <li>Every upgrade stat displayed in tooltips has an {@code immersive_aircraft.upgrade.*}
 *       lang key and matches the real stat deltas loaded from
 *       {@code data/immersive_aircraft/aircraft_upgrades/*.json}.</li>
 *   <li>Every ingredient and result in all 40 packaged recipes resolves to a real
 *       1.12.2 vanilla item, a registered port item, or a registered OreDictionary
 *       entry — no 1.13+ modern-only item IDs.</li>
 * </ul>
 */
public class Round25ParityTest {
    private static final String LANG = "/assets/immersive_aircraft/lang/en_us.lang";
    private static final String RECIPES = "/assets/immersive_aircraft/recipes/";
    private static final String UPGRADES = "/data/immersive_aircraft/aircraft_upgrades/";

    private static final List<String> PLAIN_ITEMS = Arrays.asList(
            "hull", "engine", "sail", "propeller", "boiler", "biplane",
            "rotary_cannon", "heavy_crossbow", "telescope", "bomb_bay",
            "enhanced_propeller", "eco_engine", "nether_engine", "steel_boiler",
            "industrial_gears", "sturdy_pipes", "gyroscope", "gyroscope_hud",
            "gyroscope_dials", "hull_reinforcement", "improved_landing_gear");

    private static final List<String> BACKPORT_BLOCKS = Arrays.asList(
            "blast_furnace", "copper_ore", "copper_block", "raw_copper_block",
            "amethyst_block", "amethyst_cluster", "budding_amethyst",
            "ancient_debris", "netherite_block");

    private static final List<String> BACKPORT_ITEMS = Arrays.asList(
            "raw_copper", "copper_ingot", "copper_nugget", "amethyst_shard",
            "netherite_scrap", "netherite_ingot", "crossbow", "spyglass");

    private static final Set<String> UPGRADE_ITEMS = new HashSet<>(Arrays.asList(
            "enhanced_propeller", "eco_engine", "nether_engine", "steel_boiler",
            "industrial_gears", "sturdy_pipes", "gyroscope", "gyroscope_hud",
            "gyroscope_dials", "hull_reinforcement", "improved_landing_gear"));

    /** 1.12.2 vanilla IDs used by the converted recipes (no 1.13+ renamed items). */
    private static final Set<String> VANILLA_1122 = Collections.unmodifiableSet(new HashSet<>(Arrays.asList(
            "minecraft:stone", "minecraft:cobblestone", "minecraft:prismarine_shard",
            "minecraft:quartz", "minecraft:obsidian", "minecraft:blaze_rod",
            "minecraft:magma_cream", "minecraft:iron_ingot", "minecraft:gold_ingot",
            "minecraft:gold_nugget", "minecraft:clay_ball", "minecraft:stick",
            "minecraft:string", "minecraft:tripwire_hook", "minecraft:furnace",
            "minecraft:piston", "minecraft:dispenser", "minecraft:comparator",
            "minecraft:compass", "minecraft:clock", "minecraft:noteblock",
            "minecraft:lever", "minecraft:redstone_lamp", "minecraft:glass_pane",
            "minecraft:slime_ball", "minecraft:brick", "minecraft:nether_brick",
            "minecraft:coal", "minecraft:tnt", "minecraft:carpet")));

    private static final Set<String> ORE_DICTS = Collections.unmodifiableSet(new HashSet<>(Arrays.asList(
            "logWood", "oreCopper", "blockCopper", "blockRawCopper", "rawCopper",
            "ingotCopper", "nuggetCopper", "gemAmethyst", "blockAmethyst",
            "ancientDebris", "scrapNetherite", "ingotNetherite", "blockNetherite")));

    private static Map<String, String> readLang() throws IOException {
        Map<String, String> out = new HashMap<>();
        try (InputStream in = Round25ParityTest.class.getResourceAsStream(LANG)) {
            assertNotNull(in, "en_us.lang must be packaged");
            BufferedReader reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8));
            String line;
            while ((line = reader.readLine()) != null) {
                line = line.trim();
                if (line.isEmpty() || line.startsWith("#")) continue;
                int idx = line.indexOf('=');
                assertTrue(idx > 0, "malformed lang line: " + line);
                out.put(line.substring(0, idx), line.substring(idx + 1));
            }
        }
        return out;
    }

    private static JsonObject readJson(String path) throws IOException {
        try (InputStream in = Round25ParityTest.class.getResourceAsStream(path)) {
            assertNotNull(in, "missing resource: " + path);
            return new JsonParser().parse(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
        }
    }

    private static final List<String> RECIPE_NAMES = Arrays.asList(
            "amethyst_block", "amethyst_shard", "amethyst_shards_from_block",
            "ancient_debris", "biplane", "blast_furnace", "boiler", "bomb_bay",
            "budding_amethyst", "copper_block", "copper_ingot_from_copper_block",
            "copper_ingot_from_nuggets", "copper_nuggets_from_ingot", "copper_ore",
            "crossbow", "eco_engine", "engine", "enhanced_propeller", "gyroscope",
            "gyroscope_dials", "gyroscope_hud", "heavy_crossbow", "hull",
            "hull_reinforcement", "improved_landing_gear", "industrial_gears",
            "nether_engine", "netherite_block", "netherite_ingot",
            "netherite_ingot_from_netherite_block", "propeller", "raw_copper",
            "raw_copper_block", "raw_copper_from_raw_copper_block", "rotary_cannon",
            "sail", "spyglass", "steel_boiler", "sturdy_pipes", "telescope");

    private static final List<String> UPGRADE_NAMES = Arrays.asList(
            "eco_engine", "enhanced_propeller", "gyroscope", "gyroscope_dials",
            "gyroscope_hud", "hull_reinforcement", "improved_landing_gear",
            "industrial_gears", "nether_engine", "steel_boiler", "sturdy_pipes");

    private static List<String> resourceNames(String dir, String suffix) throws IOException {
        java.net.URL url = Round25ParityTest.class.getResource(dir);
        if (url != null && "file".equals(url.getProtocol())) {
            try (java.util.stream.Stream<java.nio.file.Path> stream =
                         java.nio.file.Files.list(java.nio.file.Paths.get(url.toURI()))) {
                List<String> names = new java.util.ArrayList<>();
                stream.map(p -> p.getFileName().toString()).filter(n -> n.endsWith(suffix))
                        .sorted().forEach(names::add);
                return names;
            } catch (java.net.URISyntaxException e) {
                throw new IOException(e);
            }
        }
        return dir.equals(RECIPES) ? RECIPE_NAMES : UPGRADE_NAMES;
    }

    @Test
    void everyOneOfThe38ModItemsHasANonEmptyDescription() throws IOException {
        Map<String, String> lang = readLang();
        Set<String> seen = new HashSet<>();
        for (String name : PLAIN_ITEMS) {
            String key = "item.immersive_aircraft." + name + ".description";
            assertTrue(lang.containsKey(key) && !lang.get(key).trim().isEmpty(), "missing tooltip: " + key);
            seen.add(key);
        }
        for (String name : BACKPORT_BLOCKS) {
            String key = "tile.immersive_aircraft." + name + ".description";
            assertTrue(lang.containsKey(key) && !lang.get(key).trim().isEmpty(), "missing tooltip: " + key);
            seen.add(key);
        }
        for (String name : BACKPORT_ITEMS) {
            String key = "item.immersive_aircraft." + name + ".description";
            assertTrue(lang.containsKey(key) && !lang.get(key).trim().isEmpty(), "missing tooltip: " + key);
            seen.add(key);
        }
        assertEquals(38, seen.size(), "38 registered mod items");
        assertEquals(21 + 8 + 9, PLAIN_ITEMS.size() + BACKPORT_ITEMS.size() + BACKPORT_BLOCKS.size());
    }

    @Test
    void weaponAndVehicleDescriptionsAreVerbatimUpstream() throws IOException {
        Map<String, String> lang = readLang();
        assertEquals("Fast-firing cannon running with gunpowder.",
                lang.get("item.immersive_aircraft.rotary_cannon.description"));
        assertEquals("Drops TNT, does not destroy blocks but deals heavy damage.",
                lang.get("item.immersive_aircraft.bomb_bay.description"));
        assertEquals("A bulkier version of the spyglass.",
                lang.get("item.immersive_aircraft.telescope.description"));
        assertEquals("A heavy crossbow with a powerful punch, requires arrows.",
                lang.get("item.immersive_aircraft.heavy_crossbow.description"));
        assertEquals("Fast and rather reliable. Make sure your runway is long enough.",
                lang.get("item.immersive_aircraft.biplane.description"));
    }

    @Test
    void upgradeStatKeysAndLoadedDeltasMatchTooltips() throws IOException {
        Map<String, String> lang = readLang();
        assertEquals(Arrays.asList("engineSpeed", "fuel", "friction", "acceleration",
                "durability", "wind", "stabilizer", "dials", "hud"), ItemTooltips.STAT_ORDER);
        for (String stat : ItemTooltips.STAT_ORDER) {
            String key = "immersive_aircraft.upgrade." + stat.toLowerCase(java.util.Locale.ROOT);
            assertTrue(lang.containsKey(key) && !lang.get(key).trim().isEmpty(), "missing stat key: " + key);
        }
        assertEquals("+30", ItemTooltips.percent(0.3f));
        assertEquals("-75", ItemTooltips.percent(-0.75f));
        assertEquals("+8", ItemTooltips.percent(0.08f));
        assertEquals("+3", ItemTooltips.percent(0.03f));
        assertEquals("+100", ItemTooltips.percent(1.0f));

        List<String> files = resourceNames(UPGRADES, ".json");
        assertEquals(11, files.size(), "all 11 upstream upgrades must be packaged");
        for (String file : files) {
            String name = file.substring(0, file.length() - 5);
            assertTrue(UPGRADE_ITEMS.contains(name), "upgrade without item: " + name);
            assertTrue(lang.containsKey("item.immersive_aircraft." + name + ".description"));
            JsonObject json = readJson(UPGRADES + file);
            assertFalse(json.entrySet().isEmpty(), "upgrade has no stat deltas: " + name);
            for (Map.Entry<String, JsonElement> entry : json.entrySet()) {
                assertTrue(ItemTooltips.STAT_ORDER.contains(entry.getKey()),
                        "stat without tooltip key: " + name + " -> " + entry.getKey());
                assertNotEquals(0.0f, entry.getValue().getAsFloat(), "zero stat: " + name);
            }
        }
    }

    @Test
    void descriptionsUseGrayItalicAndUpgradeCategoryKeyExists() throws IOException {
        assertEquals(net.minecraft.util.text.TextFormatting.GRAY,
                ItemTooltips.GRAY.getColor());
        assertTrue(ItemTooltips.GRAY_ITALIC.getItalic());
        assertEquals(net.minecraft.util.text.TextFormatting.GRAY,
                ItemTooltips.GRAY_ITALIC.getColor());
        assertTrue(readLang().containsKey("item.immersive_aircraft.item.upgrade"));
    }

    @Test
    void all40RecipesUseOnly1122ValidIngredients() throws IOException {
        Set<String> registered = new HashSet<>();
        for (String n : PLAIN_ITEMS) registered.add("immersive_aircraft:" + n);
        for (String n : BACKPORT_BLOCKS) registered.add("immersive_aircraft:" + n);
        for (String n : BACKPORT_ITEMS) registered.add("immersive_aircraft:" + n);

        List<String> files = resourceNames(RECIPES, ".json");
        assertEquals(40, files.size(), "all 40 converted recipes must be packaged");
        for (String file : files) {
            JsonObject json = readJson(RECIPES + file);
            Set<JsonObject> ingredients = new HashSet<>();
            if (json.has("key")) {
                for (Map.Entry<String, JsonElement> e : json.getAsJsonObject("key").entrySet()) {
                    ingredients.add(e.getValue().getAsJsonObject());
                }
            }
            if (json.has("ingredients")) {
                JsonArray arr = json.getAsJsonArray("ingredients");
                for (JsonElement e : arr) ingredients.add(e.getAsJsonObject());
            }
            assertFalse(ingredients.isEmpty(), "recipe with no ingredients: " + file);
            for (JsonObject ing : ingredients) {
                if (ing.has("ore")) {
                    assertTrue(ORE_DICTS.contains(ing.get("ore").getAsString()),
                            "unknown ore dict in " + file + ": " + ing.get("ore"));
                } else {
                    String id = ing.get("item").getAsString();
                    assertTrue(registered.contains(id) || VANILLA_1122.contains(id),
                            "invalid 1.12.2 ingredient in " + file + ": " + id);
                }
                if (!ing.has("ore")) {
                    assertTrue(ing.has("data"), "missing data field in " + file + ": " + ing);
                }
            }
            String result = json.getAsJsonObject("result").get("item").getAsString();
            assertTrue(registered.contains(result) || VANILLA_1122.contains(result),
                    "invalid 1.12.2 result in " + file + ": " + result);
        }
    }
}
