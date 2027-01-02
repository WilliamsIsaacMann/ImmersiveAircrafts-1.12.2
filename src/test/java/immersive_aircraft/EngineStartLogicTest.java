package immersive_aircraft;

import immersive_aircraft.entity.misc.DamagePerformance;
import immersive_aircraft.entity.misc.EngineStartLogic;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.*;

/** Guards damaged-engine failed starts, stall timing and damage wobble. */
public class EngineStartLogicTest {
    private static String source(String relative) throws Exception {
        return new String(Files.readAllBytes(Paths.get("src/main/java/" + relative)), StandardCharsets.UTF_8);
    }

    @Test
    public void healthyEngineAlwaysStartsOnFirstAttempt() {
        assertEquals(1.0f, EngineStartLogic.chanceOfSuccess(1, 1.0f), 1e-6f);
        assertEquals(1.0f, EngineStartLogic.chanceOfSuccess(1, DamagePerformance.DAMAGE_TOLERANCE), 1e-6f);
        assertEquals(1.0f, EngineStartLogic.chanceOfSuccess(1, Float.NaN), 1e-6f);
        assertEquals(1.0f, EngineStartLogic.chanceOfSuccess(0, 0.0f), 1e-6f);
        assertEquals(1.0f, EngineStartLogic.chanceOfSuccess(-1, 0.2f), 1e-6f);
    }

    @Test
    public void damagedFirstTryChanceIsBelowOneAndDecreasesWithDamage() {
        assertEquals(0.15f + 0.65f * (0.667f / DamagePerformance.DAMAGE_TOLERANCE),
                EngineStartLogic.chanceOfSuccess(1, 0.667f), 1e-5f);
        assertEquals(0.475f, EngineStartLogic.chanceOfSuccess(1, 0.4f), 1e-5f);
        assertEquals(0.3125f, EngineStartLogic.chanceOfSuccess(1, 0.2f), 1e-5f);
        assertEquals(0.15f, EngineStartLogic.chanceOfSuccess(1, 0.0f), 1e-5f);
        assertTrue(EngineStartLogic.chanceOfSuccess(1, 0.79f) < 1.0f);
        float previous = 0.0f;
        for (int i = 0; i <= 8; i++) {
            float chance = EngineStartLogic.chanceOfSuccess(1, i / 10.0f);
            assertTrue(chance >= previous, "first-try chance must increase with health");
            assertTrue(chance <= 1.0f);
            previous = chance;
        }
    }

    @Test
    public void secondTrialHas95PercentSuccessChance() {
        assertEquals(0.95f, EngineStartLogic.chanceOfSuccess(2, 0.0f), 1e-6f);
        assertEquals(0.95f, EngineStartLogic.chanceOfSuccess(2, 0.667f), 1e-6f);
        Random random = new Random(3301);
        int successes = 0;
        for (int i = 0; i < 2000; i++) {
            if (random.nextFloat() < EngineStartLogic.chanceOfSuccess(2, 0.2f)) {
                successes++;
            }
        }
        assertTrue(successes >= 1860 && successes <= 1940,
                "second-trial success rate must be 95% +/- 2%, got " + successes + "/2000");
    }

    @Test
    public void thirdTrialAlwaysSucceeds() {
        assertEquals(1.0f, EngineStartLogic.chanceOfSuccess(3, 0.0f), 1e-6f);
        assertEquals(1.0f, EngineStartLogic.chanceOfSuccess(4, 0.2f), 1e-6f);
        Random random = new Random(3302);
        int successes = 0;
        for (int i = 0; i < 2000; i++) {
            if (random.nextFloat() < EngineStartLogic.chanceOfSuccess(3, 0.05f)) {
                successes++;
            }
        }
        assertEquals(2000, successes, "third trial must always succeed");
    }

    @Test
    public void stallTicksArePositiveAndLongerWithMoreDamage() {
        assertEquals(40, EngineStartLogic.stallTicks(1.0f));
        assertEquals(40, EngineStartLogic.stallTicks(DamagePerformance.DAMAGE_TOLERANCE));
        assertEquals(40, EngineStartLogic.stallTicks(Float.NaN));
        assertEquals(50, EngineStartLogic.stallTicks(0.667f));
        assertEquals(70, EngineStartLogic.stallTicks(0.4f));
        assertEquals(85, EngineStartLogic.stallTicks(0.2f));
        assertEquals(100, EngineStartLogic.stallTicks(0.0f));
        assertEquals(100, EngineStartLogic.stallTicks(-2.0f));
        int previous = 0;
        for (int i = 10; i >= 0; i--) {
            int ticks = EngineStartLogic.stallTicks(i / 10.0f);
            assertTrue(ticks >= 40 && ticks <= 100);
            assertTrue(ticks >= previous, "stall window must not shrink as damage grows");
            previous = ticks;
        }
    }

    @Test
    public void startupDelayAndPropellerFactorsAreMonotonicAndBounded() {
        assertEquals(1.0f, EngineStartLogic.startupDelayFactor(1.0f), 1e-5f);
        assertEquals(1.0f, EngineStartLogic.startupDelayFactor(0.8f), 1e-5f);
        assertEquals(4.0f, EngineStartLogic.startupDelayFactor(0.0f), 1e-5f);
        assertEquals(1.0f, EngineStartLogic.propellerFactor(1.0f), 1e-5f);
        assertEquals(0.55f, EngineStartLogic.propellerFactor(0.0f), 1e-5f);
        float prevDelay = 0.0f;
        float prevProp = 0.0f;
        for (int i = 0; i <= 10; i++) {
            float h = i / 10.0f;
            float delay = EngineStartLogic.startupDelayFactor(h);
            float prop = EngineStartLogic.propellerFactor(h);
            assertTrue(delay >= 1.0f && delay <= 4.0f);
            assertTrue(prop >= 0.55f && prop <= 1.0f);
            assertTrue(delay <= prevDelay || i == 0, "startup delay must grow with damage");
            assertTrue(prop >= prevProp || i == 0, "propeller speed must fall with damage");
            prevDelay = delay;
            prevProp = prop;
        }
    }

    @Test
    public void engineVehicleAndRendererWireFailedStartsAndDamageWobble() throws Exception {
        String engine = source("immersive_aircraft/entity/EngineVehicle.java");
        assertTrue(engine.contains("DamagePerformance.startupDelayFactor(getHealth())"));
        assertTrue(engine.contains("DamagePerformance.propellerFactor(getHealth())"));
        assertTrue(engine.contains("EngineStartLogic.chanceOfSuccess(startAttempts, getHealth())"));
        assertTrue(engine.contains("EngineStartLogic.stallTicks(getHealth())"));
        assertTrue(engine.contains("enginePower.reset(0.0f)"));
        assertTrue(engine.contains("engine start succeeded: attempt={} health={}"));
        assertTrue(engine.contains("engine start failed: attempt={} health={} stallIn={}ticks"));
        assertTrue(engine.contains("engine stalled: attempt={} health={}"));
        assertTrue(engine.contains("org.apache.logging.log4j.LogManager"));
        assertFalse(engine.contains("client."), "EngineVehicle must not reference client-only classes");

        String aircraft = source("immersive_aircraft/entity/AircraftEntity.java");
        assertTrue(aircraft.contains("private void applyDamageWobble()"),
                "damage wobble must perturb real entity attitude");
        assertTrue(aircraft.contains("setXRot(rotationPitch + (pitch - lastWobblePitch))"));
        assertTrue(aircraft.contains("setYRot(rotationYaw + (yaw - lastWobbleYaw))"));
        assertTrue(aircraft.contains("setZRot(getRoll() + (roll - lastWobbleRoll))"));
        assertTrue(aircraft.contains("DamageWobble.takeoffClear(wobbleAirborneTicks, posY - wobbleTakeoffGroundY)"),
                "physical wobble only arms after a sustained, clear takeoff");
        assertTrue(aircraft.contains("wobbleIntensity = DamageWobble.blendStrength(wobbleIntensity, true)"),
                "physical wobble eases in after takeoff instead of snapping on");

        String renderer = source("immersive_aircraft/client/render/entity/renderer/VehicleEntityRenderer.java");
        assertFalse(renderer.contains("damage * 4.5"),
                "render-only damage wobble must be replaced by physical attitude wobble");
        assertFalse(renderer.contains("Math.sin(t * 7.3)"));

        // Periodic 20-second damaged-engine power cut requiring pilot re-enable.
        assertTrue(engine.contains("EngineFailureLogic.FAILURE_INTERVAL_TICKS"));
        assertTrue(engine.contains("EngineFailureLogic.failureChance(getHealth())"));
        assertTrue(engine.contains("engineCutAwaitingRelease"));
        assertTrue(engine.contains("damaged engine power lost"));
    }
}
