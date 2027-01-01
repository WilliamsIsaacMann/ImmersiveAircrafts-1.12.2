package immersive_aircraft;

import immersive_aircraft.client.render.entity.renderer.utils.DamageAppearance;
import immersive_aircraft.entity.misc.DamagePerformance;
import immersive_aircraft.entity.misc.DamageWobble;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Round 42 parity guards: first-person-only full-tilt attitude camera (no third-person
 * perspective angle change, no MouseFlight +/-90 clamp), cumulative engine soot and
 * wing holes, and airborne-only lift loss plus strong unattended nose-down descent
 * while preserving broken-runway takeoff.
 */
public class Round42ParityTest {
    private static String source(String relative) throws Exception {
        return new String(Files.readAllBytes(Paths.get("src/main/java/" + relative)), StandardCharsets.UTF_8);
    }

    @Test
    public void attitudeCouplingIsFirstPersonOnlyAndNeverClamped() throws Exception {
        String client = source("immersive_aircraft/ClientMain.java");
        assertTrue(client.contains("if (client.gameSettings.thirdPersonView != 0 || !Main.firstPersonGetter.isFirstPerson()) {\n                return;\n            }"),
                "camera attitude coupling must return immediately outside first person");
        assertFalse(client.contains("MouseFlight.getCameraPitchOffset()"),
                "third-person / MouseFlight view offsets must not leak into the camera");
        assertFalse(client.contains("boolean thirdPerson"),
                "third-person branch must be gone");
        assertTrue(client.contains("event.setPitch(event.getPitch() + vehicle.getViewXRot(partialTicks))"),
                "full unclamped interpolated vehicle pitch must be added in first person");
        assertTrue(client.contains("event.setRoll(event.getRoll() + vehicle.getRoll(partialTicks))"),
                "full positive vehicle roll must be added in first person");

        String mouse = source("immersive_aircraft/client/MouseFlight.java");
        assertFalse(mouse.contains("float pitchOffset"),
                "MouseFlight must no longer fold vehicle pitch into player.rotationPitch (±90 clamp)");
        assertTrue(mouse.contains("setView(player, player.rotationYaw + sign * yawOffset, player.rotationPitch - sign * viewOffset)"),
                "MouseFlight must apply only the camera-pitch view offset");

        String player = source("immersive_aircraft/client/render/entity/renderer/IAPlayerRenderer.java");
        assertTrue(player.contains("-vehicle.getViewXRot") || player.contains("- vehicle.getViewXRot"),
                "third-person player renderer must keep its inverse vehicle tilt");
    }

    @Test
    public void engineSootAndWingHolesIntensifyCumulatively() throws Exception {
        String appearance = source("immersive_aircraft/client/render/entity/renderer/utils/DamageAppearance.java");
        assertTrue(appearance.contains("ENGINE_SOOT_CENTRES"), "fixed engine soot centres must exist");
        assertTrue(appearance.contains("ENGINE_SOOT_RADIUS"), "engine soot must grow with stage");
        assertTrue(appearance.contains("ENGINE_SOOT_STRENGTH"), "engine soot must darken with stage");
        assertTrue(appearance.contains("drawSoot(pixels, w, h,"), "engine soot pass must run on the texture");
        assertTrue(appearance.contains("MAX_WING_HOLES_FRACTION = 0.28f"),
                "wing hole budget must be much larger than the previous 10%");
        assertTrue(appearance.contains("ENGINE_MULTIPLIER = {1.0f, 0.70f, 0.50f, 0.32f, 0.18f}"),
                "engine must darken to 18% of pristine on a wreck");
        assertEquals(0.28f, DamageAppearance.MAX_WING_HOLES_FRACTION, 1e-6f);
        assertEquals(0.18f, DamageAppearance.ENGINE_MULTIPLIER[4], 1e-6f);
        assertEquals(160, DamageAppearance.MARKS_PER_STAGE[4]);
        for (int s = 1; s < DamageAppearance.STAGE_COUNT; s++) {
            assertTrue(DamageAppearance.ENGINE_SOOT_RADIUS[s] >= DamageAppearance.ENGINE_SOOT_RADIUS[s - 1]);
            assertTrue(DamageAppearance.ENGINE_SOOT_STRENGTH[s] >= DamageAppearance.ENGINE_SOOT_STRENGTH[s - 1]);
        }
        assertEquals(8, DamageAppearance.ENGINE_SOOT_CENTRES.length);
    }

    @Test
    public void unattendedDamagedPlaneNosesDownAndSinksHarder() throws Exception {
        assertEquals(14.0f, DamageWobble.MAX_DOWNWARD_PITCH_BIAS_DEGREES, 1e-5f);
        assertEquals(0.90f, DamageWobble.MAX_DOWNWARD_SINK_FRACTION, 1e-5f);
        assertEquals(0.45f, DamagePerformance.AIRBORNE_LIFT_LOSS, 1e-5f);
        assertEquals(1.0f, DamagePerformance.airborneLiftFactor(1.0f), 1e-6f);
        assertEquals(1.0f, DamagePerformance.airborneLiftFactor(Float.NaN), 1e-6f);
        assertEquals(0.55f, DamagePerformance.airborneLiftFactor(0.0f), 1e-6f);

        float prevBias = -1.0f;
        float prevLift = 2.0f;
        double prevSink = -1.0d;
        for (int i = 0; i <= 20; i++) {
            float health = 1.0f - i / 20.0f;
            float bias = DamageWobble.downwardPitchBiasDegrees(health);
            float lift = DamagePerformance.airborneLiftFactor(health);
            double sink = DamageWobble.downwardSinkAcceleration(health);
            assertTrue(bias >= prevBias, "nose-down bias must grow with damage");
            assertTrue(lift <= prevLift, "airborne lift must weaken with damage");
            assertTrue(sink >= prevSink, "sink must grow with damage");
            assertTrue(sink < DamagePerformance.GRAVITY,
                    "sink must stay below gravity so a full-speed climb can still fight it");
            prevBias = bias;
            prevLift = lift;
            prevSink = sink;
        }
        // Even at 50% health the mean nose-down bias is immediate and the nose never rises.
        assertTrue(DamageWobble.downwardPitchBiasDegrees(0.5f) >= 4.0f,
                "a half-broken plane must already pitch noticeably downward");
        double minPitch = Double.POSITIVE_INFINITY;
        for (int i = 0; i < 400; i++) {
            minPitch = Math.min(minPitch, DamageWobble.pitchDegrees(0.5f, i * 0.05d));
        }
        assertTrue(minPitch > 0.0d, "unattended half-broken plane must never push the nose up");

        String airplane = source("immersive_aircraft/entity/AirplaneEntity.java");
        assertTrue(airplane.contains("Math.min(1.0d, getLiftEfficiency("),
                "lift must be capped before the airborne-only penalty");
        assertTrue(airplane.contains("if (!onGround) {\n            lift *= DamagePerformance.airborneLiftFactor(getHealth());\n        }"),
                "airborne lift loss must not affect ground takeoff");
    }

    @Test
    public void brokenPlaneStillTakesOffAtFullSpeed() {
        double cruise = 0.604d;
        float comp = DamagePerformance.TAKEOFF_LIFT_COMPENSATION;
        for (int i = 0; i <= 10; i++) {
            float health = i / 10.0f;
            double groundLift = cruise * DamagePerformance.healthSpeed(health) * 0.15d * 10.0d
                    * DamagePerformance.liftFactor(health);
            assertTrue(groundLift >= 1.0d,
                    "ground takeoff lift stays saturated for health=" + health + " (lift=" + groundLift + ")");
            assertEquals(comp, DamagePerformance.liftFactor(1.0f), 1e-6f);
        }
        // Airborne lift loss does not touch the ground compensation method.
        assertTrue(DamagePerformance.airborneLiftFactor(0.0f) < 1.0f);
    }
}
