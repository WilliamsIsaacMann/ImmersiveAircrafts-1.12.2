package immersive_aircraft;

import immersive_aircraft.entity.misc.Aerodynamics;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Guards the round-27 handling fixes:
 * <ul>
 *   <li>Gradual, rate-limited yaw/pitch steering with smooth input ramping and pitch clamps.</li>
 *   <li>Locked automatic takeoff climb-out until the takeoff limit (speed + height) is passed;
 *       only then is manual up/down steering enabled.</li>
 *   <li>Lower maximum airspeed, hard speed ceiling, mid-air momentum floor and airborne
 *       collision slide to eliminate full stops during chunk loads.</li>
 * </ul>
 */
public class Round27ParityTest {
    private static String readSource(String path) throws IOException {
        return new String(Files.readAllBytes(Paths.get("src/main/java", path)), StandardCharsets.UTF_8);
    }

    @Test
    public void steeringIsGradualAndRateLimited() {
        assertTrue(Aerodynamics.STEER_RESPONSE <= 0.06f,
                "Control input must ramp gradually instead of snapping");
        assertTrue(Aerodynamics.MAX_YAW_RATE <= 1.5f,
                "Yaw rate must be gradual (degrees/tick)");
        assertTrue(Aerodynamics.MAX_PITCH_RATE <= 1.0f,
                "Pitch rate must be gradual (degrees/tick)");
        assertTrue(Aerodynamics.MAX_PITCH_UP < 0.0f && Aerodynamics.MAX_PITCH_DOWN > 0.0f,
                "Pitch must be clamped both nose-up and nose-down");
        assertTrue(Aerodynamics.PITCH_AUTO_LEVEL > 0.0f && Aerodynamics.PITCH_AUTO_LEVEL < 0.2f);
        assertTrue(Aerodynamics.MAX_YAW_RATE < Aerodynamics.MAX_PITCH_RATE + 1.0f);
    }

    @Test
    public void takeoffLimitGatesManualPitch() {
        assertTrue(Aerodynamics.TAKEOFF_UNLOCK_SPEED > Aerodynamics.takeoffSpeed(),
                "Manual pitch must unlock only after passing takeoff speed");
        assertTrue(Aerodynamics.TAKEOFF_UNLOCK_HEIGHT >= 8.0f,
                "Manual pitch must unlock only after clearing a safe climb height");
        assertTrue(Aerodynamics.AUTO_CLIMB_PITCH < 0.0f && Aerodynamics.AUTO_CLIMB_PITCH > -10.0f,
                "Automatic takeoff climb must be a gentle nose-up pitch");
    }

    @Test
    public void fastestSpeedIsReducedAndCapped() {
        assertTrue(Aerodynamics.PROP_MAX_SPEED < 3.5f, "Propeller top speed must stay chunk-stream friendly");
        assertTrue(Aerodynamics.MAX_TOTAL_SPEED <= 3.5f, "Hard ceiling must prevent runaway speed");
        assertTrue(Aerodynamics.MIN_AIR_MOMENTUM > 0.5f && Aerodynamics.MIN_AIR_MOMENTUM < 1.5f);
        for (int boost : new int[]{0, 100, 150, 300}) {
            Aerodynamics.RunwayResult result = Aerodynamics.simulateRunway(0.0275f, boost);
            assertTrue(result.maxSpeed <= Aerodynamics.MAX_TOTAL_SPEED + 0.01,
                    "Runway simulation must respect the hard speed ceiling (boost=" + boost + ")");
            assertTrue(result.maxSpeed >= 2.5,
                    "Aircraft must still reach a usable cruise speed (boost=" + boost + ")");
        }
        Aerodynamics.RunwayResult boosted = Aerodynamics.simulateRunway(0.0275f, 150);
        Aerodynamics.RunwayResult longBoost = Aerodynamics.simulateRunway(0.0275f, 300);
        assertEquals(boosted.liftoffDistance, longBoost.liftoffDistance, 0.10,
                "Extra boost must not shorten the ~70-block minimum runway");
    }

    @Test
    public void entityWiringImplementsGradualControlsTakeoffLockAndCollisionSlide() throws IOException {
        String aircraft = readSource("/immersive_aircraft/entity/AircraftEntity.java");
        String vehicle = readSource("/immersive_aircraft/entity/VehicleEntity.java");
        String aero = readSource("/immersive_aircraft/entity/misc/Aerodynamics.java");

        assertTrue(aircraft.contains("yawInputSmoothed") && aircraft.contains("pitchInputSmoothed"));
        assertTrue(aircraft.contains("Aerodynamics.STEER_RESPONSE"));
        assertTrue(aircraft.contains("Aerodynamics.MAX_YAW_RATE * yawInputSmoothed"));
        assertTrue(aircraft.contains("Aerodynamics.MAX_PITCH_RATE * pitchInputSmoothed"));
        assertTrue(aircraft.contains("Aerodynamics.AUTO_CLIMB_PITCH"));
        assertTrue(aircraft.contains("takeoffClimbActive")
                && aircraft.contains("takeoffClimbComplete")
                && aircraft.contains("isTakeoffClimbActive")
                && aircraft.contains("isTakeoffClimbComplete"));
        assertTrue(aircraft.contains("Aerodynamics.MAX_TOTAL_SPEED")
                && aircraft.contains("Aerodynamics.MIN_AIR_MOMENTUM"));
        assertTrue(aircraft.contains("void clampVehicleMotion()"));
        assertTrue(vehicle.contains("clampVehicleMotion();"));
        assertTrue(vehicle.contains("if (collidedHorizontally && !onGround")
                && vehicle.contains("motionX = prevMotionX * 0.55d"),
                "Airborne horizontal collisions must slide instead of dead-stopping");
        assertTrue(aero.contains("MAX_PITCH_UP = -18.0f") && aero.contains("MAX_PITCH_DOWN = 20.0f"));
    }
}
