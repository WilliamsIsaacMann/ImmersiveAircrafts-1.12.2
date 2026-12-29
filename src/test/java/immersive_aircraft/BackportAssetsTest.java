package immersive_aircraft;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Guards against the 1.12.2 client "textureless blocks" resource failures:
 * backported Block items must have an inventory model
 * ({@code models/item/<name>.json}), and recipe ingredients must use 1.12.2
 * item names plus the mandatory {@code data} field for Forge's
 * {@code CraftingHelper.getItemStackBasic}.
 *
 * <p>Also guards the LWJGL2 {@code glGetFloat} ThreadLocal buffer fix in
 * {@code BBModelRenderer}: without {@code clear()} the buffer position ends at
 * 16 and the next cube render throws {@code IllegalArgumentException: Number
 * of remaining buffer elements is 0, must be at least 16}.</p>
 */
public class BackportAssetsTest {
    private static final String ASSETS = "/assets/immersive_aircraft/";
    private static final List<String> BLOCKS = Arrays.asList(
            "amethyst_block", "amethyst_cluster", "ancient_debris", "blast_furnace",
            "budding_amethyst", "copper_block", "copper_ore", "netherite_block",
            "raw_copper_block");

    private static JsonObject json(String path) throws Exception {
        try (InputStream in = BackportAssetsTest.class.getResourceAsStream(ASSETS + path)) {
            assertNotNull(in, "missing resource: " + path);
            return new JsonParser().parse(new InputStreamReader(in, StandardCharsets.UTF_8))
                    .getAsJsonObject();
        }
    }

    @Test
    public void everyBackportBlockHasItemModelAndTextures() throws Exception {
        for (String name : BLOCKS) {
            JsonObject itemModel = json("models/item/" + name + ".json");
            assertEquals("immersive_aircraft:block/" + name, itemModel.get("parent").getAsString(),
                    "item model parent for " + name);
            JsonObject blockState = json("blockstates/" + name + ".json");
            assertNotNull(blockState.get("variants"), "blockstate variants for " + name);
            JsonObject blockModel = json("models/block/" + name + ".json");
            JsonObject textures = blockModel.getAsJsonObject("textures");
            assertNotNull(textures, "block model textures for " + name);
            for (java.util.Map.Entry<String, JsonElement> entry : textures.entrySet()) {
                JsonElement tex = entry.getValue();
                String path = tex.getAsString();
                assertTrue(path.startsWith("immersive_aircraft:"), "owned texture: " + path);
                String png = "/assets/" + path.replace(':', '/').replaceFirst("/", "/textures/") + ".png";
                try (InputStream in = BackportAssetsTest.class.getResourceAsStream(png)) {
                    assertNotNull(in, "missing block texture " + png + " referenced by " + name);
                }
            }
        }
    }

    @Test
    public void recipesUse112ItemNamesAndDataFields() throws Exception {
        List<String> recipes = Arrays.asList(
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
        for (String name : recipes) {
            JsonObject recipe = json("recipes/" + name + ".json");
            walk(recipe, name);
        }
    }

    private static void walk(JsonElement element, String recipe) {
        if (element.isJsonObject()) {
            JsonObject object = element.getAsJsonObject();
            if (object.has("item") && object.get("item").isJsonPrimitive()) {
                String item = object.get("item").getAsString();
                assertNotEquals("minecraft:white_carpet", item, "1.12.2 has no white_carpet in " + recipe);
                assertNotEquals("minecraft:note_block", item, "1.12.2 item is note_block -> noteblock in " + recipe);
                assertTrue(object.has("data") && object.get("data").isJsonPrimitive(),
                        "Forge 1.12.2 getItemStackBasic requires 'data' for " + item + " in " + recipe);
                if (item.equals("minecraft:carpet")) {
                    assertEquals(15, object.get("data").getAsInt(), "white carpet metadata in " + recipe);
                }
            }
            for (java.util.Map.Entry<String, JsonElement> e : object.entrySet()) {
                JsonElement child = e.getValue();
                walk(child, recipe);
            }
        } else if (element.isJsonArray()) {
            JsonArray array = element.getAsJsonArray();
            for (JsonElement child : array) {
                walk(child, recipe);
            }
        }
    }

    @Test
    public void bbModelRendererClearsMatrixBufferBeforeGlGetFloat() throws Exception {
        java.nio.file.Path path = java.nio.file.Paths.get(
                "src/main/java/immersive_aircraft/client/render/entity/renderer/utils/BBModelRenderer.java");
        String source = new String(java.nio.file.Files.readAllBytes(path), StandardCharsets.UTF_8);
        int calls = 0;
        String[] lines = source.split("\\R");
        for (int i = 0; i < lines.length; i++) {
            if (lines[i].contains("GL11.glGetFloat(GL11.GL_MODELVIEW_MATRIX, matrixBuffer)")) {
                calls++;
                boolean cleared = false;
                for (int j = Math.max(0, i - 8); j < i; j++) {
                    if (lines[j].contains("matrixBuffer.clear()")) cleared = true;
                }
                assertTrue(cleared, "MATRIX_BUFFER must be cleared before glGetFloat at line " + (i + 1));
            }
        }
        assertEquals(2, calls, "expected both glGetFloat sites in BBModelRenderer");
    }
}
