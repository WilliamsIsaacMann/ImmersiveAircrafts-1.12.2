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
 * <p>Also guards the canonical 1.12.2 rendering and sound conventions:
 * {@code BBModelRenderer} emits local coordinates (no manual
 * {@code GL_MODELVIEW_MATRIX} multiplication), and {@code Sounds} static
 * events registered once via {@code SoundRegistration} match
 * {@code sounds.json} and the packaged OGG files.</p>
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
    public void bbModelRendererUsesLocalVertexCoordinates() throws Exception {
        java.nio.file.Path path = java.nio.file.Paths.get(
                "src/main/java/immersive_aircraft/client/render/entity/renderer/utils/BBModelRenderer.java");
        String source = new String(java.nio.file.Files.readAllBytes(path), StandardCharsets.UTF_8);
        assertFalse(source.contains("GL11.GL_MODELVIEW_MATRIX"),
                "1.12.2 BufferBuilder.pos applies GL_MODELVIEW_MATRIX itself; manual transform double-transforms");
        assertFalse(source.contains("GL11.glGetFloat(GL11.GL_MODELVIEW_MATRIX"),
                "1.12.2 BufferBuilder.pos applies GL_MODELVIEW_MATRIX itself; no manual matrix query");
        assertTrue(source.contains("BufferUtils.createFloatBuffer(16)"),
                "LWJGL2 glGetFloat needs a direct 16-float buffer");
        assertFalse(source.contains("FloatBuffer.allocate"),
                "Heap FloatBuffer is not direct and crashes LWJGL2 glGetFloat");
        assertTrue(source.contains("buffer.pos(v.x, v.y, v.z)"), "renderFaces must emit local coordinates");
        assertTrue(source.contains("buffer.pos(v.x + wx, v.y, v.z + wz)"),
                "renderSailObject must emit local coordinates");
    }

    @Test
    public void soundEventsMatchSoundsJsonAndOggFiles() throws Exception {
        JsonObject soundsJson = json("sounds.json");
        List<String> names = Arrays.asList(
                "engine_start", "engine_start_bamboo_hopper", "engine_start_warship",
                "warship", "propeller", "propeller_bamboo_hopper", "propeller_small",
                "propeller_tiny", "woosh", "repair", "cannon");
        assertEquals(11, soundsJson.entrySet().size(), "sounds.json key count");
        for (String name : names) {
            JsonObject entry = soundsJson.getAsJsonObject(name);
            assertNotNull(entry, "sounds.json missing key " + name);
            JsonElement soundList = entry.get("sounds");
            assertTrue(soundList.isJsonArray() && soundList.getAsJsonArray().size() > 0,
                    "sounds.json empty sound list for " + name);
            for (JsonElement sound : soundList.getAsJsonArray()) {
                String ogg;
                if (sound.isJsonPrimitive()) {
                    ogg = sound.getAsString();
                } else {
                    ogg = sound.getAsJsonObject().get("name").getAsString();
                }
                assertTrue(ogg.startsWith("immersive_aircraft:"), "owned sound: " + ogg);
                String oggPath = "/assets/" + ogg.replace(':', '/').replaceFirst("/", "/sounds/") + ".ogg";
                try (InputStream in = BackportAssetsTest.class.getResourceAsStream(oggPath)) {
                    assertNotNull(in, "missing sound file " + oggPath + " for " + name);
                }
            }
        }
        String soundsSource = new String(java.nio.file.Files.readAllBytes(
                java.nio.file.Paths.get("src/main/java/immersive_aircraft/Sounds.java")), StandardCharsets.UTF_8);
        assertFalse(soundsSource.contains("Supplier"), "Sounds must hold static final SoundEvents, not lazy suppliers");
        String regSource = new String(java.nio.file.Files.readAllBytes(
                java.nio.file.Paths.get("src/main/java/immersive_aircraft/SoundRegistration.java")), StandardCharsets.UTF_8);
        assertTrue(regSource.contains("@Mod.EventBusSubscriber"), "use 1.12.2 RegistryEvent sound registration");
        assertTrue(regSource.contains("RegistryEvent.Register<SoundEvent>"), "register on Forge's sound registry event");
    }
}
