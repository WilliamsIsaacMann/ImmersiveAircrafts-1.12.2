package immersive_aircraft;

import immersive_aircraft.entity.misc.Aerodynamics;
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
 * Guards the round-26 runway/aerodynamics and CBC engine-smoke work:
 * <ul>
 *   <li>Full-throttle hands-off takeoff needs ~200 blocks of runway; the fastest
 *       firework booster needs ~70 blocks; acceleration is progressive instead
 *       of instantly reaching top speed.</li>
 *   <li>Lift is quadratic in airspeed, stalls past the critical angle of attack,
 *       drag grows quadratically, and rolling resistance vanishes as lift reaches
 *       weight.</li>
 *   <li>All 10 verbatim CBC {@code explosion_smoke0..9.png} frames are packaged
 *       as 16x16 engine smoke sprites and stitched into the 1.12.2 atlas; no
 *       {@code FLAME} particle is emitted by damaged/broken aircraft.</li>
 * </ul>
 */
public class Round26ParityTest {
    private static final float ENGINE_SPEED = 0.0275f;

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
        String relative = path.startsWith("/") ? path.substring(1) : path;
        return new String(Files.readAllBytes(Paths.get("src/main/java", relative)), StandardCharsets.UTF_8);
    }

    private static String sha256(byte[] data) throws Exception {
        MessageDigest digest = MessageDigest.getInstance("SHA-256");
        byte[] hash = digest.digest(data);
        StringBuilder sb = new StringBuilder();
        for (byte b : hash) {
            sb.append(String.format("%02x", b & 0xFF));
        }
        return sb.toString();
    }

    @Test
    public void unboostedTakeoffNeedsAbout200BlocksOfRunway() {
        Aerodynamics.RunwayResult result = Aerodynamics.simulateRunway(ENGINE_SPEED, 0);
        assertTrue(result.airborne, "Biplane must take off at full throttle");
        assertEquals(200.0, result.liftoffDistance, 20.0,
                "Unboosted ground roll should be ~200 blocks");
        assertTrue(result.liftoffTick > 100 && result.liftoffTick < 170,
                "Acceleration must spread across ~6-8 seconds, not snap instantly");
        assertTrue(result.liftoffSpeed > 2.1 && result.liftoffSpeed < 2.6,
                "Rotation speed should match wing lift-off speed (~2.8 blocks/tick)");
        assertTrue(result.maxSpeed > result.liftoffSpeed + 0.4,
                "Aircraft must continue accelerating to a higher maximum speed in the air");
    }

    @Test
    public void boostedTakeoffNeedsAbout70BlocksOfRunway() {
        Aerodynamics.RunwayResult result = Aerodynamics.simulateRunway(ENGINE_SPEED, 150);
        assertTrue(result.airborne);
        assertEquals(70.0, result.liftoffDistance, 10.0,
                "Boosted ground roll should be ~70 blocks");
        assertTrue(result.liftoffTick > 35 && result.liftoffTick < 70,
                "Boosted acceleration must still take ~2 seconds");

        Aerodynamics.RunwayResult longerBoost = Aerodynamics.simulateRunway(ENGINE_SPEED, 300);
        assertEquals(result.liftoffDistance, longerBoost.liftoffDistance, 0.10,
                "Extra fireworks must extend burn time, not shorten the ~70-block minimum runway");
        assertTrue(longerBoost.maxSpeed > result.maxSpeed,
                "A longer burn should still provide extra airspeed after liftoff");
    }

    @Test
    public void liftAndDragFollowAerodynamicCurves() {
        assertEquals(2.22, Aerodynamics.takeoffSpeed(), 0.03);
        float clNeutral = Aerodynamics.liftCoefficient(Aerodynamics.INCIDENCE);
        assertEquals(1.0f, clNeutral, 0.001f);
        float clStall = Aerodynamics.liftCoefficient(Aerodynamics.STALL_ANGLE);
        float clPostStall = Aerodynamics.liftCoefficient(Aerodynamics.STALL_ANGLE + 0.25f);
        assertTrue(clStall > clNeutral);
        assertTrue(clPostStall < clStall * 0.5f, "Wing must lose lift past critical AoA");

        float liftAt2 = Aerodynamics.liftForce(2.0, clNeutral);
        float liftAt4 = Aerodynamics.liftForce(4.0, clNeutral);
        assertEquals(4.0f, liftAt4 / liftAt2, 0.001f, "Lift is quadratic in speed");
        assertEquals(Aerodynamics.GRAVITY,
                Aerodynamics.liftForce(Aerodynamics.takeoffSpeed(),
                        Aerodynamics.liftCoefficient(
                                Aerodynamics.INCIDENCE + Aerodynamics.GROUND_ROTATION_AUTHORITY)),
                0.001f, "At takeoff speed with ground rotation authority lift should equal weight");

        float drag2 = Aerodynamics.parasiticDrag(2.0) + Aerodynamics.inducedDrag(2.0, clNeutral);
        float drag4 = Aerodynamics.parasiticDrag(4.0) + Aerodynamics.inducedDrag(4.0, clNeutral);
        assertEquals(4.0f, drag4 / drag2, 0.001f, "Drag is quadratic in speed");
        assertTrue(Aerodynamics.propellerEfficiency(Aerodynamics.PROP_MAX_SPEED) == 0.0f
                && Aerodynamics.propellerEfficiency(0.0) == 1.0f);
        assertTrue(Aerodynamics.groundRollingRetention(0.0f) < Aerodynamics.groundRollingRetention(Aerodynamics.GRAVITY),
                "Rolling resistance vanishes as lift unloads the wheels");
        assertEquals(1.0f, Aerodynamics.groundRollingRetention(Aerodynamics.GRAVITY), 0.001f);
        assertEquals(0.0f, Aerodynamics.steeringFactor(0.0f), 0.001f);
        assertTrue(Aerodynamics.steeringFactor(1.0f) == 1.0f);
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
        String aero = readSource("/immersive_aircraft/entity/misc/Aerodynamics.java");
        String boost = readSource("/immersive_aircraft/entity/InventoryVehicleEntity.java");

        assertTrue(client.contains("FRAME_COUNT = 10") && client.contains("FIRST_FRAME = 4")
                && client.contains("LAST_FRAME = 9"));
        assertTrue(client.contains("TextureStitchEvent.Pre") && client.contains("registerSprite"));
        assertTrue(client.contains("Main.engineSmokeEmitter = EngineSmokeClient::spawn"));
        assertTrue(particle.contains("getFXLayer()") && particle.contains("return 1;"));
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
        assertTrue(aero.contains("ENGINE_THRUST_SCALE = 3.60f")
                && aero.contains("PROP_MAX_SPEED = 3.3f"));
        assertTrue(boost.contains("Aerodynamics.boostThrust(getBoost())"));
    }
}
