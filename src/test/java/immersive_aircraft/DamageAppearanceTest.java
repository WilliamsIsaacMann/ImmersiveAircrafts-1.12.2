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
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/** Guards cumulative, reversible whole-plane damage appearance and damage-scaled vanilla smoke. */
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

    private static double luminance(int p) {
        return 0.2126 * ((p >>> 16) & 0xFF) + 0.7152 * ((p >>> 8) & 0xFF) + 0.0722 * (p & 0xFF);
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

    private static int countOpaqueInRegion(int[] pixels, int size, int x0, int x1, int y0, int y1) {
        int count = 0;
        for (int y = y0; y < y1; y++) {
            for (int x = x0; x < x1; x++) {
                if ((pixels[y * size + x] >>> 24) != 0) {
                    count++;
                }
            }
        }
        return count;
    }

    private static double averageLuminanceInRegion(int[] pixels, int size, int x0, int x1, int y0, int y1) {
        double sum = 0.0;
        int count = 0;
        for (int y = y0; y < y1; y++) {
            for (int x = x0; x < x1; x++) {
                int p = pixels[y * size + x];
                if ((p >>> 24) != 0) {
                    sum += luminance(p);
                    count++;
                }
            }
        }
        assertTrue(count > 0, "region (" + x0 + ".." + x1 + ", " + y0 + ".." + y1 + ") must contain painted pixels");
        return sum / count;
    }

    private static double averageEngineLuminance(int[] pixels, int size) {
        return averageLuminanceInRegion(pixels, size,
                DamageAppearance.ENGINE_X0, DamageAppearance.ENGINE_X1,
                DamageAppearance.ENGINE_Y0, DamageAppearance.ENGINE_Y1);
    }

    private static Map<String, Integer> biplaneObjectFaces() throws Exception {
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
        return objectFaces;
    }

    @Test
    public void stageThresholdsAreMonotonicAndHandleNaN() {
        assertEquals(4, DamageAppearance.STAGE_THRESHOLDS.length);
        assertEquals(DamageAppearance.STAGE_COUNT, DamageAppearance.MARKS_PER_STAGE.length);
        assertEquals(DamageAppearance.STAGE_COUNT, DamageAppearance.GLOBAL_MULTIPLIER.length);
        assertEquals(DamageAppearance.STAGE_COUNT, DamageAppearance.ENGINE_MULTIPLIER.length);
        for (int i = 1; i < DamageAppearance.STAGE_THRESHOLDS.length; i++) {
            assertTrue(DamageAppearance.STAGE_THRESHOLDS[i] < DamageAppearance.STAGE_THRESHOLDS[i - 1]);
        }
        for (int i = 1; i < DamageAppearance.MARKS_PER_STAGE.length; i++) {
            assertTrue(DamageAppearance.MARKS_PER_STAGE[i] >= DamageAppearance.MARKS_PER_STAGE[i - 1],
                    "damage event counts must be cumulative and monotonic");
            assertTrue(DamageAppearance.GLOBAL_MULTIPLIER[i] <= DamageAppearance.GLOBAL_MULTIPLIER[i - 1],
                    "global darkening must increase with stage");
            assertTrue(DamageAppearance.ENGINE_MULTIPLIER[i] <= DamageAppearance.ENGINE_MULTIPLIER[i - 1],
                    "engine darkening must increase with stage");
        }
        assertEquals(1.0f, DamageAppearance.GLOBAL_MULTIPLIER[0]);
        assertEquals(1.0f, DamageAppearance.ENGINE_MULTIPLIER[0]);
        assertTrue(DamageAppearance.GLOBAL_MULTIPLIER[4] < 0.70f, "whole plane must visibly darken");
        assertTrue(DamageAppearance.ENGINE_MULTIPLIER[4] < 0.45f, "engine must darken the most");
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
        assertEquals(0, DamageAppearance.MARKS_PER_STAGE[0]);
        assertArrayEquals(before, pixels(DamageAppearance.applyDamage(pristine, -5)));
    }

    @Test
    public void wholePlaneDarkensAndWingsAccumulateScraps() throws Exception {
        BufferedImage pristine = pristine();
        int[] base = pixels(pristine);
        int size = pristine.getWidth();
        int wingOpaque = countOpaqueInRegion(base, size, DamageAppearance.WING_X0, size, 0, size);
        assertTrue(wingOpaque > 1000, "wing UV region must contain substantial painted area");
        assertTrue(averageLuminanceInRegion(base, size, 0, DamageAppearance.WING_X0, 0, size) > 0.0);

        double prevWingLum = averageLuminanceInRegion(base, size, DamageAppearance.WING_X0, size, 0, size);
        int[] wingHoles = new int[DamageAppearance.STAGE_COUNT];
        int[] bodyHoles = new int[DamageAppearance.STAGE_COUNT];
        for (int stage = 1; stage < DamageAppearance.STAGE_COUNT; stage++) {
            int[] damaged = pixels(DamageAppearance.applyDamage(pristine, stage));
            double wingLum = averageLuminanceInRegion(damaged, size, DamageAppearance.WING_X0, size, 0, size);
            assertTrue(wingLum < prevWingLum,
                    "wing average luminance must strictly decrease at stage " + stage
                            + " (" + wingLum + " vs " + prevWingLum + ")");
            prevWingLum = wingLum;
            wingHoles[stage] = wingOpaque
                    - countOpaqueInRegion(damaged, size, DamageAppearance.WING_X0, size, 0, size);
            bodyHoles[stage] = countOpaqueInRegion(base, size, 0, DamageAppearance.WING_X0, 0, size)
                    - countOpaqueInRegion(damaged, size, 0, DamageAppearance.WING_X0, 0, size);
        }
        assertEquals(0, wingHoles[1], "stage 1 must have no wing scraps/holes yet");
        assertTrue(wingHoles[4] >= 40,
                "stage 4 must punch many alpha-0 scraps in the wings, got " + wingHoles[4]);
        assertTrue(wingHoles[4] > wingHoles[1] + 30,
                "stage 4 must have significantly more wing scraps than stage 1");
        assertTrue(wingHoles[4] > bodyHoles[4],
                "wings must accumulate more scraps than the body at stage 4 ("
                        + wingHoles[4] + " vs " + bodyHoles[4] + ")");

        // Dedicated wing scrap anchors exist alongside body anchors, and every scratch event
        // introduces one canonical anchor across the whole plane.
        assertEquals(DamageAppearance.SCRATCH_COUNT, DamageAppearance.scratchAnchors().size());
        assertEquals(DamageAppearance.BODY_ANCHOR_COUNT + DamageAppearance.WING_SCRAP_COUNT,
                DamageAppearance.SCRATCH_COUNT);
        int wingAnchors = 0;
        for (DamageAppearance.ScratchAnchor anchor : DamageAppearance.scratchAnchors()) {
            if (anchor.x >= DamageAppearance.WING_X0) {
                wingAnchors++;
            }
        }
        assertTrue(wingAnchors >= 20, "dedicated wing scrap anchors must exist: " + wingAnchors);
    }

    @Test
    public void damageIsCumulativeMonotonicAndReversibleOnRepair() throws Exception {
        BufferedImage pristine = pristine();
        int size = pristine.getWidth();
        int[] base = pixels(pristine);
        int wingOpaque = countOpaqueInRegion(base, size, DamageAppearance.WING_X0, size, 0, size);
        int bodyOpaque = countOpaqueInRegion(base, size, 0, DamageAppearance.WING_X0, 0, size);
        assertTrue(wingOpaque > 0 && bodyOpaque > 0);

        int[][] stages = new int[DamageAppearance.STAGE_COUNT][];
        for (int s = 0; s < stages.length; s++) {
            stages[s] = pixels(DamageAppearance.applyDamage(pristine, s));
        }

        // Deterministic replay: deriving stage 2 again from the pristine PNG (repair from
        // stage 4 to stage 2) is pixel-identical to the first stage 2 derivation; no new
        // marks appear and no damage lingers from the higher stage.
        assertArrayEquals(stages[2], pixels(DamageAppearance.applyDamage(pristine, 2)));
        assertArrayEquals(stages[0], pixels(DamageAppearance.applyDamage(pristine, 0)));

        double baseEngine = averageEngineLuminance(base, size);
        double baseWing = averageLuminanceInRegion(base, size, DamageAppearance.WING_X0, size, 0, size);
        for (int s = 0; s < stages.length; s++) {
            int[] cur = stages[s];
            int wingHoles = 0;
            int bodyHoles = 0;
            for (int i = 0; i < base.length; i++) {
                if ((base[i] >>> 24) == 0) {
                    assertEquals(0, cur[i] >>> 24, "transparent pixels must never become opaque");
                } else if ((cur[i] >>> 24) == 0) {
                    if ((i % size) >= DamageAppearance.WING_X0) {
                        wingHoles++;
                    } else {
                        bodyHoles++;
                    }
                } else {
                    assertEquals(base[i] >>> 24, cur[i] >>> 24, "opaque pixels must keep full alpha");
                    assertTrue(luminance(cur[i]) <= luminance(base[i]) + 1e-9,
                            "damage must never brighten a pixel");
                }
                if (s > 0) {
                    int[] prev = stages[s - 1];
                    if ((prev[i] >>> 24) == 0) {
                        assertEquals(0, cur[i] >>> 24,
                                "a hole at stage " + (s - 1) + " must remain a hole at stage " + s);
                    } else if ((cur[i] >>> 24) != 0) {
                        assertTrue(luminance(cur[i]) <= luminance(prev[i]) + 1e-9,
                                "luminance must be monotonically non-increasing from stage " + (s - 1) + " to " + s);
                    }
                }
            }
            assertTrue(wingHoles <= wingOpaque * DamageAppearance.MAX_WING_HOLES_FRACTION,
                    "wing chips must stay within the 10% budget at stage " + s + ": " + wingHoles);
            assertTrue(bodyHoles <= bodyOpaque * DamageAppearance.MAX_BODY_HOLES_FRACTION,
                    "body chips must stay within the 5% budget at stage " + s + ": " + bodyHoles);
        }
        assertTrue(countOpaque(stages[1]) == countOpaque(base), "stage 1 must not punch holes");

        double engine1 = averageEngineLuminance(stages[1], size);
        double engine2 = averageEngineLuminance(stages[2], size);
        double engine4 = averageEngineLuminance(stages[4], size);
        double wing4 = averageLuminanceInRegion(stages[4], size, DamageAppearance.WING_X0, size, 0, size);
        assertTrue(engine1 < baseEngine, "stage 1 must darken the engine");
        assertTrue(engine2 < engine1 && engine4 < engine2, "engine darkening must increase with stage");
        assertTrue(engine4 <= baseEngine * 0.55,
                "engine must be clearly the darkest part at stage 4 (ratio=" + (engine4 / baseEngine) + ")");
        assertTrue(engine4 < wing4,
                "engine must be darker than the wings at stage 4 (" + engine4 + " vs " + wing4 + ")");
        assertTrue(wing4 < baseWing * 0.75,
                "wings must visibly darken by stage 4 (ratio=" + (wing4 / baseWing) + ")");
    }

    @Test
    public void laterDamageBuildsOnEarlierScratchAnchors() throws Exception {
        List<DamageAppearance.ScratchAnchor> anchors = DamageAppearance.scratchAnchors();
        assertEquals(DamageAppearance.SCRATCH_COUNT, anchors.size());
        List<DamageAppearance.DamageEvent> events = DamageAppearance.damageEvents();
        int firstScratches = DamageAppearance.MARKS_PER_STAGE[1];
        assertEquals(anchors.size(), firstScratches, "all canonical anchors are scratched in stage 1");

        int wingChipAnchors = 0;
        int chipEvents = 0;
        for (int i = 0; i < events.size(); i++) {
            DamageAppearance.DamageEvent event = events.get(i);
            int anchor = DamageAppearance.damageEventAnchor(i);
            assertTrue(anchor >= 0 && anchor < anchors.size(), "event " + i + " has a valid anchor");
            if (i < firstScratches) {
                assertEquals(DamageAppearance.EVENT_SCRATCH, event.kind);
                assertEquals(i, anchor, "stage 1 introduces one canonical anchor per scratch");
                assertTrue(anchors.get(anchor).strength <= 0.32f, "initial scratches must be subtle");
            } else {
                assertTrue(anchor < i, "every later event must reuse an earlier anchor");
                assertTrue(event.kind == DamageAppearance.EVENT_REINFORCE
                        || event.kind == DamageAppearance.EVENT_SOOT
                        || event.kind == DamageAppearance.EVENT_CHIP);
            }
            if (event.kind == DamageAppearance.EVENT_SOOT) {
                assertTrue(event.radius >= 2 && event.radius <= 5, "soot streaks stay small (2..5 px)");
                assertTrue(event.strength >= 0.20f && event.strength <= 0.40f);
            }
            if (event.kind == DamageAppearance.EVENT_CHIP) {
                chipEvents++;
                if (anchors.get(anchor).x >= DamageAppearance.WING_X0) {
                    wingChipAnchors++;
                }
            }
        }
        assertTrue(chipEvents > 0);
        assertTrue(wingChipAnchors > chipEvents * 0.5f,
                "most chip/scrap events must be concentrated on wing anchors");
        assertEquals(DamageAppearance.MARKS_PER_STAGE[DamageAppearance.STAGE_COUNT - 1],
                events.size(), "canonical event list length must equal the last stage prefix");
    }

    @Test
    public void faceDamageIsMonotonicAndNestedAcrossStages() throws Exception {
        Map<String, Integer> objectFaces = biplaneObjectFaces();
        // Three elements share the name "mesh", so the merged name map has 3 keys (frame, mesh, banner_0).
        assertTrue(objectFaces.size() >= 3);
        int totalFaces = 0;
        for (int count : objectFaces.values()) {
            totalFaces += count;
        }
        assertTrue(totalFaces >= 100);

        for (int stage = 0; stage < DamageAppearance.STAGE_COUNT; stage++) {
            int hidden = 0;
            for (Map.Entry<String, Integer> entry : objectFaces.entrySet()) {
                String name = entry.getKey();
                int hiddenInObject = 0;
                for (int face = 0; face < entry.getValue(); face++) {
                    DamageAppearance.FaceDamage d = DamageAppearance.faceDamage(stage, name, face);
                    assertTrue(d.soot >= 0.0f && d.soot <= DamageAppearance.MAX_FACE_SOOT);
                    assertTrue(d.soot <= 0.25f);
                    if (stage < 3) {
                        assertFalse(d.hidden, "no faces hide before stage 3");
                    }
                    if (name.toLowerCase().contains("banner")) {
                        assertFalse(d.hidden, "banner faces must never hide");
                    }
                    if (face == 0) {
                        assertFalse(d.hidden, "face 0 of every object must stay visible");
                    }
                    if (stage > 0) {
                        DamageAppearance.FaceDamage prev = DamageAppearance.faceDamage(stage - 1, name, face);
                        assertTrue(d.soot >= prev.soot, "face soot must never decrease on repair progression");
                        if (prev.hidden) {
                            assertTrue(d.hidden, "hidden faces must stay hidden as damage increases");
                        }
                    }
                    if (d.hidden) {
                        hidden++;
                        hiddenInObject++;
                    }
                }
                assertTrue(hiddenInObject < entry.getValue(),
                        "object " + name + " must keep at least one visible face at stage " + stage);
            }
            assertTrue(hidden <= totalFaces * 0.08f,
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

    @Test
    public void damageScaledVanillaSmokeIsWiredAndVanillaOnly() throws Exception {
        String engine = source("immersive_aircraft/entity/EngineVehicle.java");
        assertFalse(engine.contains("isWithinParticleRange"),
                "no square particle range gate may suppress engine smoke");
        assertTrue(engine.contains("import net.minecraft.util.math.MathHelper;"));
        assertTrue(engine.contains("MathHelper.floor((1.0f - getHealth()) * 5.0f)"),
                "engine damage smoke must scale with 1 - health");
        assertTrue(engine.contains("EnumParticleTypes.SMOKE_NORMAL"));
        assertTrue(engine.contains("EnumParticleTypes.FLAME"),
                "upstream flame chance during spin-up must be preserved");

        String vehicle = source("immersive_aircraft/entity/VehicleEntity.java");
        assertTrue(vehicle.contains("1 + MathHelper.floor((1.0f - getHealth()) * 4.0f)"),
                "hull damage smoke must scale with 1 - health");
        assertTrue(vehicle.contains("EnumParticleTypes.SMOKE_NORMAL"));
        assertTrue(vehicle.contains("EnumParticleTypes.FLAME"),
                "upstream flame below 0.5 health must be preserved");
        assertTrue(vehicle.contains("EnumParticleTypes.WATER_BUBBLE"),
                "upstream water bubble logic must be preserved");

        // No CBC or custom particle manager/texture references in either path.
        for (String src : new String[]{engine, vehicle}) {
            assertFalse(src.contains("CBCExplosion"), "CBC explosion particles were reverted");
            assertFalse(src.contains("EngineSmoke"), "custom engine smoke was reverted");
            assertFalse(src.contains("explosion_smoke"), "custom smoke textures were reverted");
            assertFalse(src.contains("ParticleManager"), "custom particle manager was reverted");
        }
    }
}
