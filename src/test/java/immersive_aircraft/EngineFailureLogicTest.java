package immersive_aircraft;

import immersive_aircraft.entity.misc.DamagePerformance;
import immersive_aircraft.entity.misc.EngineFailureLogic;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;

import static org.junit.jupiter.api.Assertions.*;

/** Guards round-40 20-second damaged-engine random power-loss events. */
public class EngineFailureLogicTest {
    private static String source(String relative) throws Exception {
        return new String(Files.readAllBytes(Paths.get("src/main/java/" + relative)), StandardCharsets.UTF_8);
    }

    @Test
    public void failureIntervalIsTwentySecondsAndHealthyPlanesNeverFail() {
        assertEquals(400, EngineFailureLogic.FAILURE_INTERVAL_TICKS, "20 seconds = 400 ticks at 20 TPS");
        assertEquals(0.70f, EngineFailureLogic.BASE_FAILURE_CHANCE, 1e-5f);
        assertEquals(0.95f, EngineFailureLogic.MAX_FAILURE_CHANCE, 1e-5f);

        assertEquals(0.0f, EngineFailureLogic.failureChance(1.0f), 1e-5f);
        assertEquals(0.0f, EngineFailureLogic.failureChance(DamagePerformance.DAMAGE_TOLERANCE), 1e-5f);
        assertEquals(0.0f, EngineFailureLogic.failureChance(Float.NaN), 1e-5f);
        assertEquals(0.70f, EngineFailureLogic.failureChance(0.799f), 0.01f,
                "70% base chance at the onset of structural damage");
        assertEquals(0.95f, EngineFailureLogic.failureChance(0.0f), 1e-5f);
        assertEquals(0.95f, EngineFailureLogic.failureChance(-1.0f), 1e-5f);
    }

    @Test
    public void failureChanceRisesMonotonicallyAsDamageIncreases() {
        assertEquals(0.0f, EngineFailureLogic.failureChance(DamagePerformance.DAMAGE_TOLERANCE), 1e-5f);
        float previous = EngineFailureLogic.failureChance(0.0f);
        for (int i = 1; i <= 15; i++) {
            float health = i / 20.0f; // 0.05 .. 0.75 (strictly broken)
            float chance = EngineFailureLogic.failureChance(health);
            assertTrue(chance <= previous, "damage probability must rise as health falls (health=" + health + ")");
            assertTrue(chance >= 0.70f - 1e-5f && chance <= 0.95f + 1e-5f,
                    "broken-plane probability must stay in [70%, 95%]");
            previous = chance;
        }
    }

    @Test
    public void engineVehicleCutsPowerAndRequiresManualPilotReEnable() throws Exception {
        String engine = source("immersive_aircraft/entity/EngineVehicle.java");
        assertTrue(engine.contains("engineFailureTicks >= EngineFailureLogic.FAILURE_INTERVAL_TICKS"));
        assertTrue(engine.contains("EngineFailureLogic.failureChance(getHealth())"));
        assertTrue(engine.contains("setEngineTarget(0.0f)"), "engine target must be cut to zero");
        assertTrue(engine.contains("enginePower.reset(0.0f)"), "engine power must be cut to zero");
        assertTrue(engine.contains("engineCutAwaitingRelease = true"), "pilot re-enable latch must be set");
        assertTrue(engine.contains("pilot must re-enable"));
        assertTrue(engine.contains("if (!world.isRemote && engineCutAwaitingRelease)"),
                "server must ignore held throttle until pilot releases and re-enables");
        assertTrue(engine.contains("if (engineTarget <= 0.0f) {\n                engineCutAwaitingRelease = false;"),
                "throttle release must clear the latch so the pilot can re-enable manually");
        assertFalse(engine.contains("engineCutAwaitingRelease = false;\n            }\n        }\n        if (getFuelUtilization()"),
                "latch must not auto-clear in a way that re-enables the engine");
    }
}
