package immersive_aircraft;

import immersive_aircraft.entity.misc.DamageWobble;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Round 55 guards: broken-plane wobble must not engage while rolling on the runway
 * (onGround flicker near liftoff) and must blend in gently after a clear takeoff
 * instead of popping at full amplitude at wheel-up.
 */
public class Round55ParityTest {
    private static String source(String relative) throws Exception {
        return new String(Files.readAllBytes(Paths.get("src/main/java/" + relative)), StandardCharsets.UTF_8);
    }

    @Test
    public void wobbleOnlyArmsAfterSustainedClearTakeoff() {
        assertTrue(DamageWobble.TAKEOFF_CLEARANCE_BLOCKS >= 2.0d,
                "wobble must wait until the plane is clearly above the runway");
        assertTrue(DamageWobble.TAKEOFF_HOLD_TICKS >= 10,
                "wobble must require sustained airborne ticks, not a single onGround flicker");
        assertTrue(DamageWobble.WOBBLE_BLEND_TICKS >= 20,
                "wobble must ease in over about a second after takeoff");

        assertFalse(DamageWobble.takeoffClear(0, 100.0d), "ground roll must never arm wobble");
        assertFalse(DamageWobble.takeoffClear(DamageWobble.TAKEOFF_HOLD_TICKS - 1, 100.0d),
                "a brief onGround flicker must not arm wobble");
        assertFalse(DamageWobble.takeoffClear(100, DamageWobble.TAKEOFF_CLEARANCE_BLOCKS - 0.01d),
                "low ground-skim must not arm wobble");
        assertFalse(DamageWobble.takeoffClear(100, Double.NaN), "NaN clearance must not arm wobble");
        assertFalse(DamageWobble.takeoffClear(100, Double.NEGATIVE_INFINITY));
        assertTrue(DamageWobble.takeoffClear(DamageWobble.TAKEOFF_HOLD_TICKS,
                DamageWobble.TAKEOFF_CLEARANCE_BLOCKS), "clear sustained takeoff must arm wobble");
        assertTrue(DamageWobble.takeoffClear(100, 10.0d));
    }

    @Test
    public void wobbleBlendsInSmoothlyInsteadOfSnappingOn() {
        float first = DamageWobble.blendStrength(0.0f, true);
        assertEquals(DamageWobble.WOBBLE_BLEND_STEP, first, 1e-6f);
        assertTrue(first <= 0.05f + 1e-6f, "first wobble tick must be only a small fraction of full strength");

        float s = 0.0f;
        float prev = 0.0f;
        for (int i = 0; i < DamageWobble.WOBBLE_BLEND_TICKS; i++) {
            s = DamageWobble.blendStrength(s, true);
            assertTrue(s >= prev, "blend-in must be monotonic");
            prev = s;
        }
        assertEquals(1.0f, s, 1e-6f, "wobble must reach full in-air strength after the blend window");
        assertEquals(1.0f, DamageWobble.blendStrength(1.0f, true), 1e-6f, "full strength is stable");

        // Easing out and defensive initialization.
        assertEquals(0.05f, DamageWobble.blendStrength(0.10f, false), 1e-6f);
        assertEquals(0.0f, DamageWobble.blendStrength(0.0f, false), 1e-6f);
        assertEquals(0.0f, DamageWobble.blendStrength(Float.NaN, false), 1e-6f);
        assertEquals(DamageWobble.WOBBLE_BLEND_STEP, DamageWobble.blendStrength(Float.NaN, true), 1e-6f);

        // A full-damage wreck's first eased tick is at most 1 degree of pitch
        // (20 degree full wave * 5% blend), far below the old instant ~20 degree snap.
        float maxWreckPitch = DamageWobble.MAX_DOWNWARD_PITCH_BIAS_DEGREES
                + DamageWobble.MAX_PITCH_AMPLITUDE_DEGREES;
        float firstTickPitch = maxWreckPitch * first;
        assertTrue(firstTickPitch <= 1.0f + 1e-6f,
                "first takeoff wobble tick must stay gentle (pitch=" + firstTickPitch + ")");
    }

    @Test
    public void groundAndTakeoffGuardWiredInAircraftEntity() throws Exception {
        String aircraft = source("immersive_aircraft/entity/AircraftEntity.java");
        assertTrue(aircraft.contains("if (onGround) {\n            wobbleTakeoffGroundY = posY;"),
                "ground contact must capture takeoff height and reset wobble state");
        assertTrue(aircraft.contains("wobbleAirborneTicks = 0;"), "ground contact must clear airborne tick counter");
        assertTrue(aircraft.contains("wobbleTakeoffArmed = false;"), "ground contact must disarm wobble");
        assertTrue(aircraft.contains("wobbleIntensity = 0.0f;"), "ground contact must zero wobble blend strength");
        assertTrue(aircraft.contains("clearDamageWobble();"), "ground/healthy paths must remove residual wobble");
        assertTrue(aircraft.contains("wobbleAirborneTicks++;"), "airborne ticks must be counted");
        assertTrue(aircraft.contains(
                        "DamageWobble.takeoffClear(wobbleAirborneTicks, posY - wobbleTakeoffGroundY)"),
                "arming must require both sustained airborne ticks and takeoff clearance");
        assertTrue(aircraft.contains("wobbleIntensity = DamageWobble.blendStrength(wobbleIntensity, true);"),
                "wobble amplitude must ease in with the blend strength");
        assertTrue(aircraft.contains("float pitch = DamageWobble.pitchDegrees(getHealth(), t) * wobbleIntensity;"));
        assertTrue(aircraft.contains("float yaw = DamageWobble.yawDegrees(getHealth(), t) * wobbleIntensity;"));
        assertTrue(aircraft.contains("float roll = DamageWobble.rollDegrees(getHealth(), t) * wobbleIntensity;"));
        assertTrue(aircraft.contains("private void clearDamageWobble()"));
        assertFalse(aircraft.contains("if (!onGround && damage > 0.001f)"),
                "the old raw !onGround check that snapped wobble on during ground roll must be gone");
    }
}
