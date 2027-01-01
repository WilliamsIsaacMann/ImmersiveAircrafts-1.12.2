package immersive_aircraft;

import immersive_aircraft.entity.misc.DamagePerformance;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Round 37 flight-parity guards: damaged aircraft keep a positive lift/climb floor,
 * nose-up pitch is capped to realistic health-dependent angles, and S (pull) is the
 * pull-up input.
 */
public class PitchAndLiftParityTest {
    private static final float ENGINE_SPEED = 0.0275f;
    private static final float ENGINE_THRUST_SCALE = 1.25f;

    private static String source(String relative) throws Exception {
        return new String(Files.readAllBytes(Paths.get("src/main/java/" + relative)), StandardCharsets.UTF_8);
    }

    /** Upstream longitudinal balance: thrust = enginePower^2 * engineSpeed * 1.25 * taper. */
    private static double healthyCruise() {
        float maxSpeed = ENGINE_SPEED * 500.0f * DamagePerformance.BASE_SPEED_FACTOR;
        float decay = (1.0f - 0.995f * 0.999f);
        double low = 0.0;
        double high = 0.8;
        for (int i = 0; i < 80; i++) {
            double v = 0.5 * (low + high);
            float taper = (float) Math.max(0.0, Math.min(1.0, (1.0 - v * 20.0 / maxSpeed) / 0.25));
            float thrust = ENGINE_SPEED * ENGINE_THRUST_SCALE * DamagePerformance.BASE_SPEED_FACTOR * taper;
            if (thrust > decay * v) {
                low = v;
            } else {
                high = v;
            }
        }
        return 0.5 * (low + high);
    }

    @Test
    public void damagedLiftAndClimbKeepPositiveFloorsAndReachFullCompensationAtFullHealth() {
        float comp = DamagePerformance.TAKEOFF_LIFT_COMPENSATION;
        assertEquals(0.30f, DamagePerformance.MIN_HEALTH_CLIMB, 1e-5f);
        assertEquals(comp / DamagePerformance.healthSpeed(0.0f), DamagePerformance.liftFactor(0.0f), 1e-5f);
        assertEquals(comp * DamagePerformance.MIN_HEALTH_CLIMB, DamagePerformance.climbFactor(0.0f), 1e-5f);
        assertTrue(DamagePerformance.liftFactor(0.0f) > 0.0f, "a wreck must still generate lift");
        assertTrue(DamagePerformance.climbFactor(0.0f) > 0.0f, "a wreck must still generate slow climb");
        assertEquals(comp, DamagePerformance.liftFactor(1.0f), 1e-5f);
        assertEquals(comp, DamagePerformance.climbFactor(1.0f), 1e-5f);
        assertEquals(comp, DamagePerformance.liftFactor(Float.NaN), 1e-5f);
        assertEquals(comp, DamagePerformance.climbFactor(Float.NaN), 1e-5f);
        assertEquals(comp / DamagePerformance.healthSpeed(0.0f), DamagePerformance.liftFactor(-2.0f), 1e-5f);
        assertEquals(comp * DamagePerformance.MIN_HEALTH_CLIMB, DamagePerformance.climbFactor(-2.0f), 1e-5f);
        // Mild damage up to DAMAGE_TOLERANCE keeps full healthy lift/climb.
        assertEquals(comp, DamagePerformance.liftFactor(DamagePerformance.DAMAGE_TOLERANCE), 1e-5f);
        assertEquals(comp, DamagePerformance.climbFactor(DamagePerformance.DAMAGE_TOLERANCE), 1e-5f);

        float prevLift = DamagePerformance.liftFactor(0.0f);
        float prevClimb = DamagePerformance.climbFactor(0.0f);
        for (int i = 1; i <= 20; i++) {
            float h = i / 20.0f;
            float lift = DamagePerformance.liftFactor(h);
            float climb = DamagePerformance.climbFactor(h);
            assertTrue(lift <= prevLift, "lift compensation must decrease monotonically as health recovers");
            assertTrue(climb >= prevClimb, "climb must increase monotonically with health");
            assertTrue(lift > 0.0f && climb > 0.0f, "lift and climb must never collapse to zero");
            assertTrue(climb <= lift, "climb authority must not exceed lift efficiency");
            prevLift = lift;
            prevClimb = climb;
        }
    }

    @Test
    public void maxPitchUpDecreasesWithDamageWhileNoseDownStaysCapped() {
        assertEquals(22.0f, DamagePerformance.MAX_PITCH_UP_HEALTHY, 1e-5f);
        assertEquals(6.0f, DamagePerformance.MIN_PITCH_UP_WRECK, 1e-5f);
        assertEquals(35.0f, DamagePerformance.MAX_PITCH_DOWN_DEGREES, 1e-5f);
        assertEquals(22.0f, DamagePerformance.maxPitchUpDegrees(1.0f), 1e-5f);
        assertEquals(22.0f, DamagePerformance.maxPitchUpDegrees(DamagePerformance.DAMAGE_TOLERANCE), 1e-5f);
        assertEquals(6.0f, DamagePerformance.maxPitchUpDegrees(0.0f), 1e-5f);
        assertEquals(22.0f, DamagePerformance.maxPitchUpDegrees(Float.NaN), 1e-5f);
        assertEquals(6.0f, DamagePerformance.maxPitchUpDegrees(-1.0f), 1e-5f);

        float previous = DamagePerformance.maxPitchUpDegrees(0.0f);
        for (int i = 1; i <= 20; i++) {
            float limit = DamagePerformance.maxPitchUpDegrees(i / 20.0f);
            assertTrue(limit >= previous, "nose-up limit must increase monotonically with health");
            assertTrue(limit >= 6.0f && limit <= 22.0f, "nose-up limit must stay within realistic bounds");
            previous = limit;
        }
        assertTrue(DamagePerformance.maxPitchUpDegrees(0.5f) < 22.0f,
                "a damaged plane must have a smaller nose-up limit than a healthy one");
    }

    @Test
    public void takeoffStillHappensAtMaximumCruiseSpeed() {
        double cruise = healthyCruise();
        assertTrue(cruise > 0.58 && cruise < 0.62, "unboosted cruise must remain near 0.604 b/t (was " + cruise + ")");
        double liftAtCruise = cruise * 0.15 * 10.0 * DamagePerformance.liftFactor(1.0f);
        assertTrue(liftAtCruise >= 1.0d,
                "healthy cruise must saturate aerodynamic lift so takeoff occurs at max speed (lift=" + liftAtCruise + ")");

        // The damaged plane has a lower maximum speed, but lift compensation guarantees it
        // still saturates lift (zero gravity) at its OWN full speed at every health level.
        for (int i = 0; i <= 10; i++) {
            float h = i / 10.0f;
            double speed = cruise * DamagePerformance.healthSpeed(h);
            double lift = speed * 0.15 * 10.0 * DamagePerformance.liftFactor(h);
            assertTrue(lift >= 1.0d,
                    "damaged plane must take off at max speed for health=" + h + " (lift=" + lift + ")");
        }
    }

    @Test
    public void damagedPlaneAtCruiseStillClimbsSlowlyWithReducedPitch() {
        double cruise = healthyCruise();
        float healthyPitch = DamagePerformance.maxPitchUpDegrees(1.0f);
        double healthyLift = Math.min(1.0d, cruise * 0.15 * 10.0 * DamagePerformance.liftFactor(1.0f));
        double healthyGravity = DamagePerformance.GRAVITY * (1.0d - healthyLift);
        double healthyUp = ENGINE_SPEED * ENGINE_THRUST_SCALE * DamagePerformance.speedFactor(1.0f)
                * DamagePerformance.climbFactor(1.0f) * Math.sin(Math.toRadians(healthyPitch));
        double healthyNet = healthyUp - healthyGravity;
        assertTrue(healthyNet > 0.0d, "healthy plane must climb at max pitch-up");

        // Two survival punches (~0.667 health): pitch cap and climb factor both shrink,
        // but lift saturation at the plane's own max speed still allows takeoff/climb.
        float mild = 0.667f;
        float mildPitch = DamagePerformance.maxPitchUpDegrees(mild);
        assertTrue(mildPitch < healthyPitch, "damaged nose-up limit must be lower than healthy");
        double mildCruise = cruise * DamagePerformance.healthSpeed(mild);
        double mildLift = Math.min(1.0d, mildCruise * 0.15 * 10.0 * DamagePerformance.liftFactor(mild));
        double mildGravity = DamagePerformance.GRAVITY * (1.0d - mildLift);
        double mildUp = ENGINE_SPEED * ENGINE_THRUST_SCALE * DamagePerformance.speedFactor(mild)
                * DamagePerformance.climbFactor(mild) * Math.sin(Math.toRadians(mildPitch));
        double mildNet = mildUp - mildGravity;
        assertEquals(0.0d, mildGravity, 1e-9d, "damaged plane must have zero gravity at its own max cruise");
        assertTrue(mildNet > 0.0d, "mildly damaged plane must still climb (net=" + mildNet + ")");
        assertTrue(mildNet < healthyNet, "damaged climb must be slower than healthy climb");
    }

    @Test
    public void pitchCapAndPullUpSignAreWiredIntoPhysics() throws Exception {
        String damage = source("immersive_aircraft/entity/misc/DamagePerformance.java");
        assertTrue(damage.contains("TAKEOFF_LIFT_COMPENSATION / healthSpeed(currentHealth)"),
                "damaged lift must compensate for lower top speed so takeoff still occurs");
        assertTrue(damage.contains("MIN_HEALTH_CLIMB = 0.30f"));
        assertTrue(damage.contains("MAX_PITCH_UP_HEALTHY = 22.0f"));
        assertTrue(damage.contains("MIN_PITCH_UP_WRECK = 6.0f"));
        assertTrue(damage.contains("MAX_PITCH_DOWN_DEGREES = 35.0f"));
        assertTrue(damage.contains("public static float maxPitchUpDegrees(float currentHealth)"));

        String aircraft = source("immersive_aircraft/entity/AircraftEntity.java");
        assertTrue(aircraft.contains("protected void clampPitch()"));
        assertTrue(aircraft.contains("-DamagePerformance.maxPitchUpDegrees(getHealth())"));
        assertTrue(aircraft.contains("DamagePerformance.MAX_PITCH_DOWN_DEGREES"));
        assertTrue(aircraft.contains("clampPitch();"), "clampPitch must be invoked after pitch adjustments");
        // Called from both updateController (after the stabilizer) and updateVelocity (after ground/wind pitch).
        int controllerStart = aircraft.indexOf("protected void updateController()");
        int velocityStart = aircraft.indexOf("protected void updateVelocity()");
        assertTrue(controllerStart >= 0 && velocityStart > controllerStart);
        assertTrue(aircraft.substring(controllerStart, velocityStart).contains("clampPitch();"),
                "updateController must call clampPitch after its setXRot calls");
        assertTrue(aircraft.substring(velocityStart).contains("clampPitch();"),
                "updateVelocity must call clampPitch for ground and wind pitch changes");

        String airplane = source("immersive_aircraft/entity/AirplaneEntity.java");
        assertTrue(airplane.contains("MathHelper.clamp(-pressingInterpolatedZ.getSmooth(), 0.0f, 1.0f)"),
                "S (pull, negative Z input) must be the pull-up direction");
        assertTrue(airplane.contains("acceleration.y *= DamagePerformance.climbFactor(getHealth());"));

        // Damage wobble must only play once the aircraft is airborne.
        String renderer = source("immersive_aircraft/client/render/entity/renderer/VehicleEntityRenderer.java");
        assertTrue(renderer.contains("if (damage > 0.001f && !entity.onGround)"),
                "visual damage wobble must be gated on being airborne");
    }
}
