package immersive_aircraft;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import immersive_aircraft.resources.BBModelLoader;
import immersive_aircraft.resources.bbmodel.*;
import immersive_aircraft.util.math.Vector3f;
import net.minecraft.util.ResourceLocation;
import org.junit.jupiter.api.Test;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

public class BBModelParityTest {
    private static final ResourceLocation BIPLANE = new ResourceLocation("immersive_aircraft", "biplane");
    private static final String PROPELLER_UUID = "0d179eec-7ea6-e9f6-26de-d2a38bff19fa";
    private static final String RUDDER_UUID = "0f5356bf-d1db-a0d3-5d55-e15df7dbf5ed";
    private static final String ELEVATOR_UUID = "608cc016-4ac7-aa84-e556-d2a2c3656529";

    private static JsonObject readBiplaneJson() throws Exception {
        try (InputStream stream = BBModelParityTest.class.getResourceAsStream("/assets/immersive_aircraft/objects/biplane.bbmodel")) {
            assertNotNull(stream, "Missing classpath resource biplane.bbmodel");
            return new JsonParser().parse(new InputStreamReader(stream, StandardCharsets.UTF_8)).getAsJsonObject();
        }
    }

    @Test
    public void biplaneStructureMatchesRawFile() throws Exception {
        JsonObject json = readBiplaneJson();
        JsonArray elements = json.getAsJsonArray("elements");
        assertEquals(5, elements.size());

        BBModel model = new BBModel(json, BIPLANE);
        assertEquals(5, model.root.size());
        assertEquals("frame", model.root.get(0).getName());
        assertEquals("rudder", model.root.get(1).getName());
        assertEquals("elevator", model.root.get(2).getName());
        assertEquals("propeller", model.root.get(3).getName());
        assertEquals("banners", model.root.get(4).getName());
        assertEquals(1, model.textures.size());
        assertEquals(new ResourceLocation("immersive_aircraft", "textures/entity/biplane.png"),
                model.textures.get(0).location);
        assertEquals(16.0f, model.getTextureWidth(model.textures.get(0)), 1e-6f);
        assertEquals(16.0f, model.getTextureHeight(model.textures.get(0)), 1e-6f);
        assertEquals(1, model.animations.size());

        // Direct Gson count of faces, face vertices and UV pairs
        int rawFaces = 0;
        int rawUvPairs = 0;
        for (JsonElement element : elements) {
            JsonObject faces = element.getAsJsonObject().getAsJsonObject("faces");
            for (Map.Entry<String, JsonElement> face : faces.entrySet()) {
                JsonObject f = face.getValue().getAsJsonObject();
                JsonArray vertices = f.getAsJsonArray("vertices");
                if (!f.has("texture") || f.get("texture").isJsonNull() || vertices == null || vertices.size() != 4) {
                    continue;
                }
                rawFaces++;
                // Blockbench mesh format maps vertex UUID -> [u, v]; cube format uses a flat array.
                JsonElement rawUv = f.get("uv");
                rawUvPairs += rawUv.isJsonObject() ? rawUv.getAsJsonObject().size() : rawUv.getAsJsonArray().size();
            }
        }
        assertEquals(97, rawFaces);
        assertEquals(388, rawUvPairs);

        int parsedFaces = 0;
        int parsedVertices = 0;
        for (BBObject object : model.objects.values()) {
            if (object instanceof BBFaceContainer) {
                System.out.println("PARITY_FACES " + object.getName() + " " + ((BBFaceContainer) object).getFaces().iterator().hasNext());
                int cnt = 0;
                for (BBFace ff : ((BBFaceContainer) object).getFaces()) cnt++;
                System.out.println("PARITY_FACE_COUNT " + object.getName() + " " + cnt);
                for (BBFace face : ((BBFaceContainer) object).getFaces()) {
                    parsedFaces++;
                    assertEquals(4, face.vertices.length);
                    parsedVertices += face.vertices.length;
                    assertNotNull(face.texture);
                }
            }
        }
        assertEquals(rawFaces, parsedFaces, "rawFaces=" + rawFaces + " parsedFaces=" + parsedFaces
                + " objects=" + model.objects.size() + " rawUvPairs=" + rawUvPairs);
        assertEquals(rawUvPairs, parsedVertices, "rawUvPairs=" + rawUvPairs + " parsedVertices=" + parsedVertices);
    }

    @Test
    public void animationExpressionsSampleCorrectly() throws Exception {
        BBModel model = new BBModel(readBiplaneJson(), BIPLANE);
        BBAnimation animation = model.animations.get(0);
        assertTrue(animation.hasAnimator(PROPELLER_UUID));
        assertTrue(animation.hasAnimator(RUDDER_UUID));
        assertTrue(animation.hasAnimator(ELEVATOR_UUID));

        try {
            BBAnimationVariables.set("engine_rotation", 5.0f);
            Vector3f propeller = animation.sample(PROPELLER_UUID, BBAnimator.Channel.ROTATION, 0.0f);
            assertEquals(0.0f, propeller.x(), 1e-5f);
            assertEquals(0.0f, propeller.y(), 1e-5f);
            assertEquals(500.0f, propeller.z(), 1e-5f);

            BBAnimationVariables.set("pressing_interpolated_x", 0.5f);
            Vector3f rudder = animation.sample(RUDDER_UUID, BBAnimator.Channel.ROTATION, 0.0f);
            assertEquals(0.0f, rudder.x(), 1e-5f);
            assertEquals(-9.0f, rudder.y(), 1e-5f);
            assertEquals(0.0f, rudder.z(), 1e-5f);

            BBAnimationVariables.set("pressing_interpolated_z", 0.5f);
            Vector3f elevator = animation.sample(ELEVATOR_UUID, BBAnimator.Channel.ROTATION, 0.0f);
            assertEquals(-7.5f, elevator.x(), 1e-5f);
            assertEquals(0.0f, elevator.y(), 1e-5f);
            assertEquals(0.0f, elevator.z(), 1e-5f);
        } finally {
            BBAnimationVariables.set("engine_rotation", 0.0f);
            BBAnimationVariables.set("pressing_interpolated_x", 0.0f);
            BBAnimationVariables.set("pressing_interpolated_z", 0.0f);
        }
    }

    @Test
    public void expressionEvaluatorSupportsArithmeticAndVariables() {
        Map<String, Float> vars = new HashMap<>();
        vars.put("engine_rotation", 5.0f);
        vars.put("pressing_interpolated_x", 0.5f);

        assertEquals(500.0f, BBExpression.evaluate("variable.engine_rotation * 100", vars), 1e-5f);
        assertEquals(-9.0f, BBExpression.evaluate("-variable.pressing_interpolated_x * 18", vars), 1e-5f);
        assertEquals(-6.0f, BBExpression.evaluate("-(2.5 + variable.pressing_interpolated_x) * 2", vars), 1e-5f);
        assertEquals(-2.0f, BBExpression.evaluate("10 / (1 - 6)", vars), 1e-5f);
        assertEquals(0.0f, BBExpression.evaluate("variable.unknown", vars), 1e-5f);
        assertTrue(Float.isNaN(BBExpression.evaluate("variable.engine_rotation *", vars)));
        assertTrue(Float.isNaN(BBExpression.evaluate("1 + (2", vars)));
    }

    @Test
    public void modelLoaderFindsBiplaneOnClasspath() {
        BBModelLoader.load();
        assertTrue(BBModelLoader.MODELS.containsKey(BIPLANE));
        assertNotNull(BBModelLoader.MODELS.get(BIPLANE));
        assertEquals(5, BBModelLoader.MODELS.get(BIPLANE).root.size());
    }
}
