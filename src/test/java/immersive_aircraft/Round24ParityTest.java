package immersive_aircraft;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Arrays;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Regression guards for the round-24 fixes (user report: "items still textureless,
 * no wind guide render, plane is invisible when placed down, but gui, and also plane
 * physics working"):
 *
 * <ol>
 *   <li><b>Item models were never registered with the ItemModelMesher.</b> Forge 1.12.2
 *       {@code ModelLoader.loadItemModels()} only bakes {@code models/item/<name>.json} into the
 *       ModelManager; {@code ItemModelMesherForge} is populated exclusively from
 *       {@code ModelLoader.setCustomModelResourceLocation}/{@code setCustomMeshDefinition}
 *       (via {@code ModelLoader.onRegisterItems} in {@code RenderItem.registerItems}). The port
 *       never called either, so all 38 mod items fell through to
 *       {@code ModelManager.getMissingModel()}. {@code ClientMain.registerItemModels()} now
 *       registers the {@code inventory} variant for every {@code immersive_aircraft} item during
 *       preInit.</li>
 *   <li><b>The biplane was culled unless it was being ridden.</b>
 *       {@code VehicleEntityRenderer.shouldRender} passed the render-view entity's absolute
 *       world coordinates (1.12.2 {@code RenderGlobal.renderEntities} passes the interpolated
 *       view-entity position) into {@code isInRangeToRenderDist(x*x+y*y+z*z)} instead of
 *       {@code isInRangeToRender3d(x, y, z)}. At the user's base (x=314, z=801) that is
 *       741,000 > (avgEdge*64)^2 = 8,612, so the placed biplane was never drawn; riding
 *       bypassed the check through {@code isRidingOrBeingRiddenBy(player)}, which is why it
 *       was visible only while the player sat in it. Trails are drawn inside {@code doRender}
 *       and were skipped by the same cull ("no wind guide render").</li>
 *   <li><b>Trails were offset by the eye/third-person camera offset.</b>
 *       {@code TrailRenderer} subtracted {@code ActiveRenderInfo.getCameraPosition()} (the
 *       eye camera) while 1.12.2 entity rendering draws in the frame whose origin is
 *       {@code RenderManager.renderPos} (the interpolated render-view entity position;
 *       {@code orientCamera} already applies the eye-height / third-person offset to the
 *       modelview). {@code AircraftEntityRenderer.doRender} now recovers {@code renderPos}
 *       as {@code interpolatedEntityPos - doRenderOffset} and passes it to the trail
 *       renderer.</li>
 * </ol>
 */
public class Round24ParityTest {
    private static final String ROOT = "src/main/java/immersive_aircraft/";
    private static final String ASSETS = "/assets/immersive_aircraft/";

    /** Every item registered under the immersive_aircraft namespace (21 items + 8 backport items + 9 ItemBlocks). */
    private static final List<String> MOD_ITEMS = Arrays.asList(
            "hull", "engine", "sail", "propeller", "boiler", "biplane",
            "rotary_cannon", "heavy_crossbow", "telescope", "bomb_bay",
            "enhanced_propeller", "eco_engine", "nether_engine", "steel_boiler",
            "industrial_gears", "sturdy_pipes", "gyroscope", "gyroscope_hud",
            "gyroscope_dials", "hull_reinforcement", "improved_landing_gear",
            "raw_copper", "copper_ingot", "copper_nugget", "amethyst_shard",
            "netherite_scrap", "netherite_ingot", "crossbow", "spyglass",
            "blast_furnace", "copper_ore", "copper_block", "raw_copper_block",
            "amethyst_block", "amethyst_cluster", "budding_amethyst",
            "ancient_debris", "netherite_block");

    private static String source(String relativePath) throws IOException {
        Path path = Paths.get(ROOT + relativePath);
        assertTrue(Files.exists(path), "missing source file: " + path);
        return new String(Files.readAllBytes(path), StandardCharsets.UTF_8);
    }

    private static String stripComments(String source) {
        String noBlock = source.replaceAll("(?s)/\\*.*?\\*/", "");
        return noBlock.replaceAll("(?m)//.*$", "");
    }

    private static String methodBody(String source, String signature) {
        int start = source.indexOf(signature);
        assertTrue(start >= 0, "method not found: " + signature);
        int open = source.indexOf('{', start);
        int depth = 0;
        for (int i = open; i < source.length(); i++) {
            char c = source.charAt(i);
            if (c == '{') depth++;
            else if (c == '}') {
                depth--;
                if (depth == 0) return source.substring(open + 1, i);
            }
        }
        throw new AssertionError("unbalanced braces for " + signature);
    }

    private static JsonObject resourceJson(String path) throws Exception {
        try (InputStream in = Round24ParityTest.class.getResourceAsStream(ASSETS + path)) {
            assertNotNull(in, "missing resource: " + path);
            return new JsonParser().parse(new InputStreamReader(in, StandardCharsets.UTF_8))
                    .getAsJsonObject();
        }
    }

    private static boolean resourceExists(String path) {
        return Round24ParityTest.class.getResource(ASSETS + path) != null;
    }

    private static String stripNamespace(String reference) {
        int colon = reference.indexOf(':');
        return colon >= 0 ? reference.substring(colon + 1) : reference;
    }

    // ------------------------------------------------------------------
    // 1. Item model registration (Forge 1.12.2 ItemModelMesherForge)
    // ------------------------------------------------------------------

    @Test
    public void clientRegistersEveryModItemModelInPreInit() throws Exception {
        String client = stripComments(source("ClientMain.java"));
        String preInit = methodBody(client, "public void preInit(FMLPreInitializationEvent event)");
        assertTrue(preInit.contains("registerItemModels()"),
                "ClientMain.preInit must register the item models before RenderItem is constructed");

        String register = methodBody(client, "private static int registerItemModels()");
        assertTrue(register.contains("ForgeRegistries.ITEMS"),
                "registerItemModels must walk the item registry");
        assertTrue(register.contains("Main.MOD_ID.equals(name.getNamespace())"),
                "only items in the immersive_aircraft namespace are registered");
        assertTrue(register.contains("ModelLoader.setCustomModelResourceLocation(item, 0,"),
                "Forge 1.12.2 needs ModelLoader.setCustomModelResourceLocation (the ItemModelMesherForge "
                        + "never auto-registers items; without it ItemModelMesher falls back to the missing model)");
        assertTrue(register.contains("new ModelResourceLocation(name, \"inventory\")"),
                "the standard 1.12.2 item variant is <registryname>#inventory");
        assertTrue(register.contains("LOGGER.info("),
                "the registration count must be logged for runtime diagnosis");
    }

    @Test
    public void everyRegisteredItemHasAnInventoryModelAndResolvableTextures() throws Exception {
        assertEquals(38, MOD_ITEMS.size(), "21 plain items + 8 backport items + 9 backport ItemBlocks");
        for (String name : MOD_ITEMS) {
            String modelPath = "models/item/" + name + ".json";
            assertTrue(resourceExists(modelPath), "missing item model " + modelPath);
            Set<String> textures = new LinkedHashSet<>();
            Set<String> visited = new HashSet<>();
            collectTextures(modelPath, textures, visited);
            for (String texture : textures) {
                if (texture.startsWith("minecraft:") || !texture.contains(":")) {
                    continue; // vanilla texture, not part of the mod assets
                }
                String path = stripNamespace(texture);
                assertTrue(resourceExists("textures/" + path + ".png"),
                        "missing texture textures/" + path + ".png referenced by " + modelPath);
            }
        }
    }

    private static void collectTextures(String modelPath, Set<String> textures, Set<String> visited)
            throws Exception {
        if (!visited.add(modelPath)) {
            return;
        }
        JsonObject model = resourceJson(modelPath);
        JsonObject tex = model.getAsJsonObject("textures");
        if (tex != null) {
            for (Map.Entry<String, JsonElement> entry : tex.entrySet()) {
                textures.add(entry.getValue().getAsString());
            }
        }
        JsonArray overrides = model.getAsJsonArray("overrides");
        if (overrides != null) {
            for (JsonElement override : overrides) {
                String ref = override.getAsJsonObject().get("model").getAsString();
                String overridePath = "models/" + stripNamespace(ref) + ".json";
                assertTrue(resourceExists(overridePath), "missing override model " + overridePath
                        + " referenced by " + modelPath);
                collectTextures(overridePath, textures, visited);
            }
        }
        if (model.has("parent")) {
            String parent = stripNamespace(model.get("parent").getAsString());
            if (!parent.startsWith("builtin")) {
                String parentPath = "models/" + parent + ".json";
                // vanilla parents (item/generated, block/cube_all, ...) are not in the mod assets
                if (resourceExists(parentPath)) {
                    collectTextures(parentPath, textures, visited);
                }
            }
        }
    }

    // ------------------------------------------------------------------
    // 2. Biplane culling (invisible placed plane + missing trails)
    // ------------------------------------------------------------------

    @Test
    public void vehicleShouldRenderUsesVanillaCameraDistanceCheck() throws Exception {
        String renderer = stripComments(source("client/render/entity/renderer/VehicleEntityRenderer.java"));
        String shouldRender = methodBody(renderer,
                "public boolean shouldRender(T entity, ICamera camera, double x, double y, double z)");
        assertTrue(shouldRender.contains("entity.isInRangeToRender3d(x, y, z)"),
                "shouldRender must use Entity.isInRangeToRender3d(x, y, z) like vanilla Render.shouldRender");
        assertFalse(shouldRender.replaceAll("\\s+", "").contains("x*x+y*y+z*z"),
                "the absolute view-entity position must never be treated as a squared distance");
        assertTrue(shouldRender.contains("getBoundingBoxForCulling().grow(getCullingBoundingBoxInflation())"),
                "the wide wing/tail culling box must still be used for the frustum test");
        assertTrue(shouldRender.contains("camera.isBoundingBoxInFrustum(box)"),
                "the frustum test must remain");
    }

    // ------------------------------------------------------------------
    // 3. Trail ("wind guide") render frame origin
    // ------------------------------------------------------------------

    @Test
    public void trailRendererReceivesRenderManagerFrameOrigin() throws Exception {
        String aircraft = stripComments(source(
                "client/render/entity/renderer/AircraftEntityRenderer.java"));
        String doRender = methodBody(aircraft,
                "public void doRender(T entity, double x, double y, double z, float yaw, float partialTicks)");
        assertTrue(doRender.contains("entity.lastTickPosX + (entity.posX - entity.lastTickPosX) * partialTicks"),
                "renderPos is recovered from the interpolated entity position");
        assertTrue(doRender.contains("double renderPosX = entityX - x;"),
                "1.12.2 RenderManager.renderEntityStatic passes x = entityX - renderPosX");
        assertTrue(doRender.contains("TrailRenderer.render(trail, renderPosX, renderPosY, renderPosZ)"),
                "trails must be drawn relative to RenderManager.renderPos");

        String trail = stripComments(source("client/render/entity/renderer/TrailRenderer.java"));
        assertTrue(trail.contains("render(Trail trail, double renderPosX, double renderPosY, double renderPosZ)"),
                "TrailRenderer.render signature takes the render frame origin");
        assertFalse(trail.contains("cameraGetter"),
                "TrailRenderer must not subtract ActiveRenderInfo camera position (eye/third-person camera)");
        assertFalse(trail.contains("getCameraPosition"),
                "TrailRenderer must not subtract ActiveRenderInfo camera position (eye/third-person camera)");
        assertTrue(trail.contains("trail.buffer[index] - renderPosX"),
                "vertices are emitted relative to renderPos");
    }
}
