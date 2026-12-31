package immersive_aircraft;

import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.security.MessageDigest;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Guards the retained CBC engine-smoke feature:
 * <ul>
 *   <li>All 10 verbatim CreateBigCannonsTNT {@code explosion_smoke0..9.png} frames are
 *       packaged as 16x16 sprites under {@code assets/immersive_aircraft/textures/particle/}.</li>
 *   <li>1.12.2 atlas sprite registration via {@code TextureStitchEvent.Pre}, client-only
 *       hook behind {@code Main.EngineSmokeEmitter}, and zero {@code FLAME} particles
 *       from the engine or damaged/broken aircraft.</li>
 * </ul>
 */
public class EngineSmokeParityTest {
    private static final String[] CBC_SMOKE_SHA256 = {
            "a12ea13815816eed4f43ade8d88fd0cf454ab32227c3441c83f12b54502ba252",
            "c536baf40dcf0c962f4631f2d5e99d5f97d0ec83d84dc77e6410e4c00a070162",
            "52af10ea5506b3cd2ce3f92dc97e96c9fb5915b0bbd50afc8a23dbe034f35a03",
            "950afdeedb52ca9d402342599c72a7b284b5f53969e6800177ecdd6b07c2eef6",
            "798869107d9d4fe4f8ea674f8aec11b2ee817c00156646eb4dd79194d5477f94",
            "bca7d1734f12e0a9173670e7a7f9a4a3b8ade9a157fd6422108a2acc6277c4cc",
            "bd9c582ca4af7ebadb24ab01dbe83317a389c5e6d6388d3320398b1685a91005",
            "aa83f3bb47a169c66739884e76a775ac5205601fbf09735b2c0d892d02fded4c",
            "4882d0744078fc995728380f1a730de6c467e8d13a6ddbc8fefc5f061649f9f8",
            "ba8c621a03c952f09ad324862b2c8d0742b1433bc00e06f9426c48ebab1b9ba5"
    };

    private static String readSource(String path) throws IOException {
        return new String(Files.readAllBytes(Paths.get("src/main/java", path)), StandardCharsets.UTF_8);
    }

    private static String sha256(byte[] data) throws Exception {
        byte[] hash = MessageDigest.getInstance("SHA-256").digest(data);
        StringBuilder sb = new StringBuilder();
        for (byte b : hash) {
            sb.append(String.format("%02x", b & 0xFF));
        }
        return sb.toString();
    }

    @Test
    public void cbcSmokeTexturesArePackagedVerbatimAs16x16Sprites() throws Exception {
        for (int i = 0; i < CBC_SMOKE_SHA256.length; i++) {
            java.nio.file.Path path = Paths.get(
                    "src/main/resources/assets/immersive_aircraft/textures/particle/engine_smoke_" + i + ".png");
            assertTrue(Files.exists(path), "Missing CBC smoke texture: " + path);
            byte[] bytes = Files.readAllBytes(path);
            assertEquals(CBC_SMOKE_SHA256[i], sha256(bytes),
                    "Smoke frame must be byte-identical to CBC explosion_smoke" + i + ".png");
            try (InputStream in = Files.newInputStream(path)) {
                BufferedImage image = ImageIO.read(in);
                assertNotNull(image, "Invalid PNG: " + path);
                assertEquals(16, image.getWidth(), path.toString());
                assertEquals(16, image.getHeight(), path.toString());
            }
        }
    }

    @Test
    public void engineSmokeRegistrationAndNoFireGuards() throws IOException {
        String client = readSource("/immersive_aircraft/client/particle/EngineSmokeClient.java");
        String particle = readSource("/immersive_aircraft/client/particle/EngineSmokeParticle.java");
        String engine = readSource("/immersive_aircraft/entity/EngineVehicle.java");
        String vehicle = readSource("/immersive_aircraft/entity/VehicleEntity.java");
        String biplane = readSource("/immersive_aircraft/entity/BiplaneEntity.java");
        String clientMain = readSource("/immersive_aircraft/ClientMain.java");

        assertTrue(client.contains("FRAME_COUNT = 10") && client.contains("FIRST_FRAME = 4")
                && client.contains("LAST_FRAME = 9"));
        assertTrue(client.contains("TextureStitchEvent.Pre") && client.contains("registerSprite"));
        assertTrue(client.contains("Main.engineSmokeEmitter = EngineSmokeClient::spawn"));
        assertTrue(particle.contains("getFXLayer()") && particle.contains("return 1;"));
        assertTrue(particle.contains("particleScale = s *"),
                "1.12.2 setSize only sets the collision AABB; particleScale drives the rendered quad size");
        assertTrue(particle.contains("baseAlpha = 1.0f"));
        assertTrue(clientMain.contains("EngineSmokeClient.install()"));
        assertTrue(engine.contains("Main.engineSmokeEmitter.spawn"));
        assertTrue(vehicle.contains("emitDamageSmoke()"));
        assertTrue(biplane.contains("emitDamageSmoke()"));
        assertFalse(engine.contains("EnumParticleTypes.FLAME")
                || vehicle.contains("EnumParticleTypes.FLAME")
                || biplane.contains("EnumParticleTypes.FLAME"),
                "No fire particles may remain on damaged or broken aircraft");
        assertFalse(engine.contains("EnumParticleTypes.SMOKE_NORMAL"),
                "Engine smoke must use the CBC textures");
    }

    @Test
    public void damageSmokeStartsAt70PercentAndIsContinuousAt20Percent() throws IOException {
        String engine = readSource("/immersive_aircraft/entity/EngineVehicle.java");
        String vehicle = readSource("/immersive_aircraft/entity/VehicleEntity.java");
        String biplane = readSource("/immersive_aircraft/entity/BiplaneEntity.java");

        assertTrue(engine.contains("SMOKE_START_HEALTH = 0.70f"));
        assertTrue(engine.contains("SMOKE_CRITICAL_HEALTH = 0.20f"));
        assertTrue(engine.contains("health <= SMOKE_START_HEALTH"));
        assertTrue(engine.contains("health <= SMOKE_CRITICAL_HEALTH")
                && engine.contains("if (power > 0.05f || critical || damagedSmoke)"));
        assertTrue(vehicle.contains("health <= EngineVehicle.SMOKE_START_HEALTH"));
        assertTrue(vehicle.contains("health <= EngineVehicle.SMOKE_CRITICAL_HEALTH"));
        assertTrue(biplane.contains("getHealth() <= EngineVehicle.SMOKE_CRITICAL_HEALTH"),
                "Critical health must emit from both exhausts continuously");
        assertFalse(engine.contains("if (!isWithinParticleRange()"),
                "1.12.2 WorldClient.tickEntities already restricts ticking to loaded entities");
    }

    @Test
    public void smokeAlphaCompositingVariationAndDamageSpeedPenalty() throws IOException {
        String manager = readSource("/immersive_aircraft/client/particle/EngineSmokeParticleManager.java");
        String client = readSource("/immersive_aircraft/client/particle/EngineSmokeClient.java");
        String particle = readSource("/immersive_aircraft/client/particle/EngineSmokeParticle.java");
        String engine = readSource("/immersive_aircraft/entity/EngineVehicle.java");
        String airplane = readSource("/immersive_aircraft/entity/AirplaneEntity.java");
        String vehicle = readSource("/immersive_aircraft/entity/VehicleEntity.java");

        assertTrue(manager.contains("GlStateManager.depthMask(false)"),
                "Translucent smoke must not write depth or it hides puffs behind it");
        assertTrue(manager.contains("smoke.sort(backToFront)"), "Smoke must blend back-to-front");
        assertTrue(client.contains("EngineSmokeParticleManager"));
        assertTrue(particle.contains("particleMaxAge = 30 + rand.nextInt(110)")
                && particle.contains("expansionPerTick =")
                && particle.contains("buoyancy =")
                && particle.contains("startFrame ="));
        assertTrue(engine.contains("smokeSpawnCredit")
                && engine.contains("0.35f + 1.30f * rand.nextFloat()"),
                "Smoke spawn timing must be paced and randomized");
        assertTrue(engine.contains("if (power <= 0.05f && !damaged)"),
                "Pristine stationary plane must never smoke");
        assertFalse(vehicle.contains("emitDamageSmoke();\n"),
                "Damage smoke must not be emitted twice per tick");
        assertTrue(airplane.contains("float healthSpeed = 0.45f + 0.55f"),
                "Injured aircraft must lose speed");
    }
}
