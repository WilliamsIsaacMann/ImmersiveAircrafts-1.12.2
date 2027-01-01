package immersive_aircraft;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import immersive_aircraft.client.render.entity.renderer.utils.DamageAppearance;
import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.LinkedHashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/** Guards deterministic real-time pixel/face damage appearance and its client renderer wiring. */
public class DamageAppearanceTest {
    private static final String PNG = "/assets/immersive_aircraft/textures/entity/biplane.png";
    private static final String BBMODEL = "/assets/immersive_aircraft/objects/biplane.bbmodel";

    private static String source(String relative) throws Exception {
        return new String(Files.readAllBytes(Paths.get("src/main/java/" + relative)), StandardCharsets.UTF_8);
    }

    private static BufferedImage pristine() throws Exception {
        try (InputStream in = DamageAppearanceTest.class.getResourceAsStream(PNG)) {
            assertNotNull(in, "pristine biplane.png must be on the test classpath");
            BufferedImage raw = ImageIO.read(in);
            assertNotNull(raw);
            assertEquals(DamageAppearance.TEXTURE_SIZE, raw.getWidth());
            assertEquals(DamageAppearance.TEXTURE_SIZE, raw.getHeight());
            BufferedImage argb = new BufferedImage(raw.getWidth(), raw.getHeight(), BufferedImage.TYPE_INT_ARGB);
            argb.setRGB(0, 0, raw.getWidth(), raw.getHeight(),
                    raw.getRGB(0, 0, raw.getWidth(), raw.getHeight(), null, 0, raw.getWidth()), 0, raw.getWidth());
            return argb;
        }
    }

    private static int[] pixels(BufferedImage image) {
        return image.getRGB(0, 0, image.getWidth(), image.getHeight(), null, 0, image.getWidth());
    }

    private static int countOpaque(int[] pixels) {
        int count = 0;
        for (int p : pixels) {
            if ((p >>> 24) != 0) {
                count++;
            }
        }
        return count;
    }

    private static double averageEngineLuminance(int[] pixels, int size) {
        double sum = 0.0;
        int count = 0;
        for (int y = DamageAppearance.ENGINE_Y0; y < DamageAppearance.ENGINE_Y1; y++) {
            for (int x = DamageAppearance.ENGINE_X0; x < DamageAppearance.ENGINE_X1; x++) {
                int p = pixels[y * size + x];
                if ((p >>> 24) != 0) {
                    sum += 0.2126 * ((p >>> 16) & 0xFF)
                            + 0.7152 * ((p >>> 8) & 0xFF)
                            + 0.0722 * (p & 0xFF);
                    count++;
                }
            }
        }
        assertTrue(count > 0, "engine UV rectangle must contain painted pixels");
        return sum / count;
    }

    @Test
    public void stageThresholdsAreMonotonicAndHandleNaN() {
        assertEquals(4, DamageAppearance.STAGE_THRESHOLDS.length);
        for (int i = 1; i < DamageAppearance.STAGE_THRESHOLDS.length; i++) {
            assertTrue(DamageAppearance.STAGE_THRESHOLDS[i] < DamageAppearance.STAGE_THRESHOLDS[i - 1]);
        }
        assertEquals(0, DamageAppearance.stageFor(1.0f));
        assertEquals(0, DamageAppearance.stageFor(0.85f));
        assertEquals(1, DamageAppearance.stageFor(0.8499f));
        assertEquals(1, DamageAppearance.stageFor(0.65f));
        assertEquals(2, DamageAppearance.stageFor(0.6499f));
        assertEquals(2, DamageAppearance.stageFor(0.40f));
        assertEquals(3, DamageAppearance.stageFor(0.3999f));
        assertEquals(3, DamageAppearance.stageFor(0.18f));
        assertEquals(4, DamageAppearance.stageFor(0.1799f));
        assertEquals(4, DamageAppearance.stageFor(0.0f));
        assertEquals(4, DamageAppearance.stageFor(-2.0f));
        assertEquals(0, DamageAppearance.stageFor(Float.NaN));
        for (int s = 0; s < 5; s++) {
            assertFalse(DamageAppearance.stageName(s).isEmpty());
        }
        assertEquals("UNKNOWN", DamageAppearance.stageName(99));
    }

    @Test
    public void stageZeroProducesExactCopyWithoutMutatingPristine() throws Exception {
        BufferedImage pristine = pristine();
        int[] before = pixels(pristine);
        BufferedImage stage0 = DamageAppearance.applyDamage(pristine, 0);
        assertNotSame(pristine, stage0);
        assertArrayEquals(before, pixels(stage0));
        assertArrayEquals(before, pixels(pristine));
    }

    @Test
    public void stageOneAddsScratchesWhilePreservingTransparency() throws Exception {
        BufferedImage pristine = pristine();
        int[] base = pixels(pristine);
        int[] stage1 = pixels(DamageAppearance.applyDamage(pristine, 1));
        int changed = 0;
        for (int i = 0; i < base.length; i++) {
            if ((base[i] >>> 24) == 0) {
                assertEquals(0, stage1[i] >>> 24, "scratches must never make transparent pixels opaque");
            }
            if (base[i] != stage1[i]) {
                changed++;
            }
        }
        assertTrue(changed > 0, "stage 1 must visibly scratch the texture");
        assertEquals(countOpaque(base), countOpaque(stage1), "stage 1 must not punch holes");
    }

    @Test
    public void stageTwoAndFourAddHolesAndDarkenEngineProgressively() throws Exception {
        BufferedImage pristine = pristine();
        int[] base = pixels(pristine);
        int[] stage2 = pixels(DamageAppearance.applyDamage(pristine, 2));
        int[] stage4 = pixels(DamageAppearance.applyDamage(pristine, 4));
        int opaqueBase = countOpaque(base);
        int opaque2 = countOpaque(stage2);
        int opaque4 = countOpaque(stage4);
        assertTrue(opaque2 < opaqueBase, "stage 2 must punch missing-panel holes");
        assertTrue(opaque4 <= opaque2, "stage 4 must not be less damaged than stage 2");
        assertTrue(opaque4 >= opaqueBase * 0.80f, "at least 80% of painted texture must remain");
        for (int i = 0; i < base.length; i++) {
            if ((base[i] >>> 24) == 0) {
                assertEquals(0, stage2[i] >>> 24);
                assertEquals(0, stage4[i] >>> 24);
            }
        }
        double baseEngine = averageEngineLuminance(base, pristine.getWidth());
        double engine2 = averageEngineLuminance(stage2, pristine.getWidth());
        double engine4 = averageEngineLuminance(stage4, pristine.getWidth());
        assertTrue(engine2 < baseEngine, "stage 2 must blacken the engine");
        assertTrue(engine4 < engine2, "stage 4 must blacken the engine further");
    }

    @Test
    public void applyDamageIsDeterministic() throws Exception {
        BufferedImage pristine = pristine();
        assertArrayEquals(pixels(DamageAppearance.applyDamage(pristine, 3)),
                pixels(DamageAppearance.applyDamage(pristine, 3)));
        assertFalse(java.util.Arrays.equals(pixels(DamageAppearance.applyDamage(pristine, 2)),
                pixels(DamageAppearance.applyDamage(pristine, 3))));
    }

    @Test
    public void faceDamageNeverHidesTooManyFacesOrAllFacesOfAnObject() throws Exception {
        Map<String, Integer> objectFaces = new LinkedHashMap<>();
        try (InputStream in = DamageAppearanceTest.class.getResourceAsStream(BBMODEL)) {
            assertNotNull(in, "biplane.bbmodel must be on the test classpath");
            JsonObject model = new JsonParser().parse(new InputStreamReader(in, StandardCharsets.UTF_8))
                    .getAsJsonObject();
            JsonArray elements = model.getAsJsonArray("elements");
            for (JsonElement element : elements) {
                JsonObject obj = element.getAsJsonObject();
                JsonElement faces = obj.get("faces");
                int count = faces == null ? 0
                        : faces.isJsonObject() ? faces.getAsJsonObject().entrySet().size()
                        : faces.getAsJsonArray().size();
                if (count > 0) {
                    String name = obj.has("name") ? obj.get("name").getAsString() : "unnamed";
                    objectFaces.merge(name, count, Integer::sum);
                }
            }
        }
        // Three elements share the name "mesh", so the merged name map has 3 keys (frame, mesh, banner_0).
        assertTrue(objectFaces.size() >= 3);
        int totalFaces = 0;
        for (int count : objectFaces.values()) {
            totalFaces += count;
        }
        assertTrue(totalFaces >= 100);

        for (int stage = 0; stage < 5; stage++) {
            int hidden = 0;
            for (Map.Entry<String, Integer> entry : objectFaces.entrySet()) {
                String name = entry.getKey();
                int hiddenInObject = 0;
                for (int face = 0; face < entry.getValue(); face++) {
                    DamageAppearance.FaceDamage d = DamageAppearance.faceDamage(stage, name, face);
                    assertTrue(d.soot >= 0.0f && d.soot <= 0.60f);
                    if (stage < 3) {
                        assertFalse(d.hidden, "no faces hide before stage 3");
                    }
                    if (name.toLowerCase().contains("banner")) {
                        assertFalse(d.hidden, "banner faces must never hide");
                    }
                    if (d.hidden) {
                        hidden++;
                        hiddenInObject++;
                    }
                }
                assertTrue(hiddenInObject < entry.getValue(),
                        "object " + name + " must keep at least one visible face at stage " + stage);
            }
            assertTrue(hidden <= totalFaces * 0.15f,
                    "stage " + stage + " hides too many faces: " + hidden + "/" + totalFaces);
        }
        assertTrue(DamageAppearance.faceDamage(4, "mesh", 1).soot
                > DamageAppearance.faceDamage(4, "frame", 1).soot,
                "engine mesh faces must pick up extra soot");
    }

    @Test
    public void realTimeDamageAppearanceIsWiredIntoClientRenderer() throws Exception {
        String renderer = source("immersive_aircraft/client/render/entity/renderer/VehicleEntityRenderer.java");
        assertFalse(renderer.contains("health * 0.6f"), "blanket health darkening must be gone");
        assertTrue(renderer.contains("BBModelRenderer.renderModel(bbModel, entity, time, getModel(entity), "
                + "1.0f, 1.0f, 1.0f, 1.0f)"));

        String bb = source("immersive_aircraft/client/render/entity/renderer/utils/BBModelRenderer.java");
        assertTrue(bb.contains("DamageAppearance.stageFor(entity.getHealth())"));
        assertTrue(bb.contains("DamageAppearance.faceDamage(damageStage, objectName, faceIndex++)"));
        assertTrue(bb.contains("DamageTextureManager.textureForStage(damageStage)"));
        assertTrue(bb.contains("if (faceDamage.hidden)"));
        assertTrue(bb.contains(".lightmap(lightV, lightU)"), "lightmap axes must stay unswapped");
        assertFalse(bb.contains("GL11.glGetFloat"), "no LWJGL2 glGetFloat regressions");

        String manager = source("immersive_aircraft/client/render/entity/renderer/utils/DamageTextureManager.java");
        assertTrue(manager.contains("@SideOnly(Side.CLIENT)"));
        assertTrue(manager.contains("TextureUtil.readBufferedImage(stream)"));
        assertTrue(manager.contains("new DynamicTexture(image)"));
        assertTrue(manager.contains("manager.loadTexture(rl, dynamic)"));
        assertTrue(manager.contains("damage appearance textures generated"));
    }
}
