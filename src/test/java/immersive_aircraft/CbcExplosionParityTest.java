package immersive_aircraft;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Pure source/resource guards for the verbatim Create Big Cannons / Create TNT
 * explosion visuals ported into {@code immersive_aircraft.cbc}: blast wave,
 * spring–damper camera shake, deferred smoke plume, blast-ray streaks, 10
 * particle frame PNGs and the 3-variant delayed boom.
 *
 * <p>CI compiles and runs JUnit only (no OpenGL client), so these checks
 * assert the packaged source/asset contract rather than rendering output.</p>
 */
public class CbcExplosionParityTest {
    private static final String CBC = "src/main/java/immersive_aircraft/cbc/";

    private static final List<String> CLIENT_CLASSES = Arrays.asList(
            "CameraShakeHandler.java",
            "BlastWaveEffectParticle.java",
            "ShellExplosionCloudParticle.java",
            "ShellExplosionSmokeParticle.java",
            "SmokeRenderHandler.java",
            "ShellExplosionEffects.java",
            "CbcExplosionClient.java");

    private static final List<String> ENGINE_CLASSES = Arrays.asList(
            "EnhancedExplosion.java",
            "BlockCollapseHandler.java",
            "EntityEnhancedFallingBlock.java",
            "RenderEnhancedFallingBlock.java",
            "ModConfig.java",
            "ModNetwork.java",
            "SpawnExplosionMessage.java",
            "CbcExplosion.java");

    private static String source(String relative) throws Exception {
        return new String(Files.readAllBytes(Paths.get(relative)), StandardCharsets.UTF_8);
    }

    private static String cbc(String name) throws Exception {
        return source(CBC + name);
    }

    private static String squashed(String text) {
        return text.replaceAll("\\s+", " ").trim();
    }

    private static void assertContainsAll(String text, String label, String... markers) {
        for (String marker : markers) {
            assertTrue(text.contains(marker), label + " missing marker: " + marker);
        }
    }

    private static void assertBalanced(String text, String label) {
        int braces = 0;
        int parens = 0;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c == '{') braces++;
            else if (c == '}') braces--;
            else if (c == '(') parens++;
            else if (c == ')') parens--;
            assertTrue(braces >= 0 && parens >= 0, label + " has unbalanced closing delimiter");
        }
        assertEquals(0, braces, label + " brace balance");
        assertEquals(0, parens, label + " paren balance");
    }

    private static void assertResource(String path) {
        try (InputStream in = CbcExplosionParityTest.class.getResourceAsStream(path)) {
            assertNotNull(in, "missing packaged resource: " + path);
            assertTrue(in.read() >= 0, "empty packaged resource: " + path);
        } catch (Exception e) {
            fail("cannot read packaged resource " + path + ": " + e);
        }
    }

    @Test
    public void copiedClientClassesExistWithVerbatimVisualMarkers() throws Exception {
        assertContainsAll(cbc("CameraShakeHandler.java"), "CameraShakeHandler",
                "ModConfig.screenShake", "ModConfig.shakeSpringiness", "ModConfig.shakeDecay",
                "ModConfig.shakeIntensity", "delayedShakes", "immediatelyAddEffect",
                "onClientTick", "onCameraSetup", "EntityViewRenderEvent.CameraSetup", "45.0D");
        assertContainsAll(cbc("BlastWaveEffectParticle.java"), "BlastWaveEffectParticle",
                "ModConfig.blastEffectDelaySpeed", "blastRadius", "plays the explosion sound",
                "PositionedSoundRecord", "Sounds.EXPLOSION_BOOM", "SoundCategory.BLOCKS",
                "CameraShakeHandler.addShakeEffect", "this.setExpired()");
        assertContainsAll(cbc("ShellExplosionCloudParticle.java"), "ShellExplosionCloudParticle",
                "PLUME_AGE = 5", "ModConfig.showExtraShellExplosionTrails", "goldenAngle",
                "addPillarRay", "TrailSubparticle", "markAsRay", "boostHeat",
                "ModConfig.baseSmokeAmount", "ModConfig.pillarTrailSpacing");
        assertContainsAll(cbc("ShellExplosionSmokeParticle.java"), "ShellExplosionSmokeParticle",
                "FRAME_COUNT = 10", "ACTIVE_PARTICLES", "SmokeRenderHandler",
                "explosion_smoke", "Main.MOD_ID", "getFXLayer()", "renderSmoke",
                "getActiveParticles()", "markAsRay", "boostHeat", "lastTickWorldTime",
                "DefaultVertexFormats.PARTICLE_POSITION_TEX_COLOR_LMAP", "setSpriteFromAge");
        assertContainsAll(cbc("SmokeRenderHandler.java"), "SmokeRenderHandler",
                "RenderWorldLastEvent", "ShellExplosionSmokeParticle.getActiveParticles()",
                "renderSmoke", "GlStateManager.depthMask(false)", "event.getPartialTicks()");
        assertContainsAll(cbc("ShellExplosionEffects.java"), "ShellExplosionEffects",
                "spawnShellExplosion", "ModConfig.explosionVisualScale",
                "new BlastWaveEffectParticle(world, x, y, z, power)",
                "ModConfig.showShellExplosionClouds",
                "new ShellExplosionCloudParticle(world, x, y, z, power, isPlume)");
    }

    @Test
    public void engineClassesCarryVerbatimPhysicsAndSupportMarkers() throws Exception {
        for (String name : ENGINE_CLASSES) {
            assertTrue(Files.exists(Paths.get(CBC + name)), "missing CBC engine class: " + name);
            assertBalanced(cbc(name), name);
        }
        String explosion = cbc("EnhancedExplosion.java");
        assertContainsAll(explosion, "EnhancedExplosion",
                "energyAbsorptionMultiplier", "doExplosionA()", "doExplosionB(", "sendExplosionToClients()");
        String collapse = cbc("BlockCollapseHandler.java");
        assertContainsAll(collapse, "BlockCollapseHandler",
                "ArrayDeque", "support check", "BFS", "supportRangeOverrides");
        assertTrue(squashed(explosion).contains("package immersive_aircraft.cbc;"));
        assertTrue(squashed(collapse).contains("package immersive_aircraft.cbc;"));
    }

    @Test
    public void clientHookRegistersVisualsAndHandlesSpawnExplosionMessage() throws Exception {
        String hook = cbc("CbcExplosionClient.java");
        String flat = squashed(hook);
        assertContainsAll(hook, "CbcExplosionClient",
                "@SideOnly(Side.CLIENT)", "CBC explosion client visuals registered",
                "addScheduledTask", "MinecraftForge.EVENT_BUS", "RenderingRegistry");
        assertTrue(flat.contains("RenderingRegistry.registerEntityRenderingHandler(EntityEnhancedFallingBlock.class, RenderEnhancedFallingBlock::new)"),
                "falling-block renderer must be registered");
        assertTrue(flat.contains("MinecraftForge.EVENT_BUS.register(new CameraShakeHandler())"),
                "camera shake handler must be registered");
        assertTrue(flat.contains("MinecraftForge.EVENT_BUS.register(new SmokeRenderHandler())"),
                "deferred smoke handler must be registered");
        assertTrue(flat.contains("player.motionX += message.getKnockbackX()"),
                "client-authoritative knockback X must be applied");
        assertTrue(flat.contains("player.motionY += message.getKnockbackY()"),
                "client-authoritative knockback Y must be applied");
        assertTrue(flat.contains("player.motionZ += message.getKnockbackZ()"),
                "client-authoritative knockback Z must be applied");
        String packet = source("src/main/java/immersive_aircraft/cbc/SpawnExplosionMessage.java");
        assertTrue(packet.contains("public float getKnockbackX()"), "packet must expose knockback via getters");
        assertTrue(packet.contains("public double getX()"), "packet must expose blast position via getters");
        assertTrue(flat.contains("ShellExplosionEffects.spawnShellExplosion(message.getX(), message.getY(), message.getZ(), message.getPower(), message.isPlume())"),
                "explosion visuals must be spawned with the packet parameters");

        String clientMain = source("src/main/java/immersive_aircraft/ClientMain.java");
        assertTrue(clientMain.contains("import immersive_aircraft.cbc.CbcExplosionClient;"));
        assertTrue(clientMain.contains("CbcExplosionClient.register();"));
        assertFalse(source("src/main/java/immersive_aircraft/ImmersiveAircraftMod.java")
                .contains("CbcExplosionClient"), "client-only hook must never be referenced from common mod init");
    }

    @Test
    public void allCopiedClassesUseOwnPackageAndBalancedDelimiters() throws Exception {
        for (String name : CLIENT_CLASSES) {
            String text = cbc(name);
            assertTrue(text.contains("package immersive_aircraft.cbc;"), name + " wrong package");
            assertFalse(text.contains("asd.itamio"), name + " upstream package reference");
            assertFalse(text.contains("BetterTNTs"), name + " upstream mod class reference");
            assertFalse(text.contains("createtnt:"), name + " upstream resource namespace");
            assertBalanced(text, name);
        }
    }

    @Test
    public void boomSoundAndParticleFramesArePackaged() throws Exception {
        String sounds = source("src/main/java/immersive_aircraft/Sounds.java");
        assertTrue(sounds.contains("SoundEvent EXPLOSION_BOOM = create(\"explosion_boom\");"));
        assertTrue(sounds.contains("CANNON, EXPLOSION_BOOM"));
        String soundsJson = source("src/main/resources/assets/immersive_aircraft/sounds.json");
        JsonObject root = new JsonParser().parse(soundsJson).getAsJsonObject();
        assertEquals(12, root.entrySet().size(), "11 original sounds + explosion_boom");
        JsonObject boom = root.getAsJsonObject("explosion_boom");
        assertNotNull(boom, "explosion_boom entry");
        assertEquals("blocks", boom.get("category").getAsString());
        JsonArray list = boom.getAsJsonArray("sounds");
        assertEquals(3, list.size(), "3 boom variants");
        for (int i = 0; i < 3; i++) {
            JsonObject entry = list.get(i).getAsJsonObject();
            assertEquals("immersive_aircraft:explosion_boom" + (i == 0 ? "" : String.valueOf(i)),
                    entry.get("name").getAsString());
            assertFalse(entry.get("stream").getAsBoolean(), "boom should not be streamed");
        }
        for (int i = 0; i < 10; i++) {
            assertResource("/assets/immersive_aircraft/textures/particle/explosion_smoke" + i + ".png");
        }
        for (String ogg : Arrays.asList("explosion_boom.ogg", "explosion_boom1.ogg", "explosion_boom2.ogg")) {
            assertResource("/assets/immersive_aircraft/sounds/" + ogg);
        }
    }
}
