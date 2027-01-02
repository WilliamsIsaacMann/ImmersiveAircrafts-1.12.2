package immersive_aircraft;

import immersive_aircraft.entity.misc.DamagePerformance;
import immersive_aircraft.entity.misc.DamageWobble;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;

import static org.junit.jupiter.api.Assertions.*;

/** Round 41 guards: downward-biased physical wobble, first-person attitude camera, iron-ingot repair. */
public class Round41ParityTest {
    private static String source(String relative) throws Exception {
        return new String(Files.readAllBytes(Paths.get("src/main/java/" + relative)), StandardCharsets.UTF_8);
    }

    @Test
    public void wobbleDownwardBiasGrowsWithDamageAndIsZeroWhenHealthy() {
        assertEquals(0.0f, DamageWobble.downwardPitchBiasDegrees(1.0f), 1e-6f);
        assertEquals(0.0f, DamageWobble.downwardPitchBiasDegrees(Float.NaN), 1e-6f);
        assertEquals(0.0f, DamageWobble.pitchDegrees(1.0f, 12.34d), 1e-6f);
        assertEquals(0.0f, DamageWobble.yawDegrees(1.0f, 12.34d), 1e-6f);
        assertEquals(0.0f, DamageWobble.rollDegrees(1.0f, 12.34d), 1e-6f);
        assertEquals(0.0d, DamageWobble.downwardSinkAcceleration(1.0f), 1e-9d);
        assertEquals(0.0d, DamageWobble.downwardSinkAcceleration(Float.NaN), 1e-9d);

        // Positive pitch is nose down in 1.12.2. At full damage even the wave's upward
        // peak never lifts the nose: the pilot must actively pull up to fight the wobble.
        assertEquals(DamageWobble.MAX_DOWNWARD_PITCH_BIAS_DEGREES,
                DamageWobble.downwardPitchBiasDegrees(0.0f), 1e-5f);
        double minPitch = Double.POSITIVE_INFINITY;
        double maxPitch = Double.NEGATIVE_INFINITY;
        double sumPitch = 0.0d;
        int samples = 400;
        for (int i = 0; i < samples; i++) {
            double p = DamageWobble.pitchDegrees(0.0f, i * 0.05d);
            minPitch = Math.min(minPitch, p);
            maxPitch = Math.max(maxPitch, p);
            sumPitch += p;
        }
        assertTrue(minPitch >= -1e-5d, "wreck pitch wobble must never push the nose up (min=" + minPitch + ")");
        assertTrue(maxPitch >= 8.0d, "wreck must push the nose down strongly (max=" + maxPitch + ")");
        assertTrue(sumPitch / samples > 3.5d, "wreck must have a strong mean downward bias");

        float prevBias = -1.0f;
        double prevSink = -1.0d;
        for (int i = 0; i <= 20; i++) {
            float health = 1.0f - i / 20.0f;
            float bias = DamageWobble.downwardPitchBiasDegrees(health);
            double sink = DamageWobble.downwardSinkAcceleration(health);
            assertTrue(bias >= prevBias, "downward bias must grow monotonically as health drops");
            assertTrue(sink >= prevSink, "downward sink must grow monotonically as health drops");
            assertTrue(sink < DamagePerformance.GRAVITY,
                    "damaged sink must stay strictly below gravity so full-speed climb remains possible");
            assertTrue(sink <= DamagePerformance.GRAVITY * DamageWobble.MAX_DOWNWARD_SINK_FRACTION + 1e-9d);
            prevBias = bias;
            prevSink = sink;
        }
        assertTrue(DamageWobble.pitchDegrees(0.2f, 5.0d) > DamageWobble.pitchDegrees(0.8f, 5.0d),
                "a more damaged plane must be pushed farther nose-down than a healthier one");
    }

    @Test
    public void firstPersonCameraAddsPlanePitchAndPositiveRoll() throws Exception {
        String client = source("immersive_aircraft/ClientMain.java");
        assertTrue(client.contains("event.setPitch(event.getPitch() + vehicle.getViewXRot(partialTicks))"),
                "first-person view must add the plane's tilt to the player's current look angle");
        assertTrue(client.contains("event.setRoll(event.getRoll() + vehicle.getRoll(partialTicks))"),
                "camera roll must match upstream RotationalManager ZP(+vehicle roll) so the plane reads level");
        assertFalse(client.contains("-vehicle.getRoll(partialTicks)"),
                "negated roll would double the plane's roll in the pilot's view");
        // Checked-in verbatim upstream + Forge patch excerpts, asserted on CI (no /tmp clone).
        String reference = new String(Files.readAllBytes(Paths.get(
                "src/test/resources/round41/camera-rotation-order.txt")), StandardCharsets.UTF_8);
        assertTrue(reference.contains("camera.rotate(Axis.ZP.rotationDegrees(vehicle.getRoll()))"));
        assertTrue(reference.contains("camera.rotate(Axis.XP.rotationDegrees(vehicle.getXRot()))"));
        assertTrue(reference.contains("camera.rotate(Axis.XP.rotationDegrees(operator.getXRot()))"));
        assertTrue(reference.contains("camera.rotate(Axis.YP.rotationDegrees(operator.getYRot() + 180.0f))"));
        assertTrue(reference.contains("GlStateManager.func_179114_b(event.getRoll(), 0.0F, 0.0F, 1.0F)"));
        assertTrue(reference.contains("GlStateManager.func_179114_b(event.getPitch(), 1.0F, 0.0F, 0.0F)"));
        assertTrue(reference.contains("GlStateManager.func_179114_b(event.getYaw(), 0.0F, 1.0F, 0.0F)"));
        assertTrue(reference.contains("transform.rotate(Axis.XP.rotationDegrees(rotationPitch))"));
    }

    @Test
    public void repairRequiresIronIngotAndConsumesExactlyOne() throws Exception {
        String vehicle = source("immersive_aircraft/entity/VehicleEntity.java");
        assertTrue(vehicle.contains("held.getItem() == Items.IRON_INGOT"),
                "only iron ingots may repair an aircraft");
        assertTrue(vehicle.contains("getHealth() < 1.0f && hasIngot"),
                "no ingot may be consumed when already at full health");
        assertTrue(vehicle.contains("repair(Math.min(amount, 1.0f - getHealth()))"),
                "one ingot restores a capped amount of health");
        assertTrue(vehicle.contains("held.shrink(1)"), "a successful repair consumes exactly one ingot");
        assertTrue(vehicle.contains("!player.capabilities.isCreativeMode"),
                "creative mode must not consume ingots");
        assertFalse(vehicle.contains("if (hasIngot) {"),
                "round 48: holding iron ingots on a healthy plane must fall through to normal "
                        + "mounting instead of returning PASS (right-click re-sit after dismount)");
        assertFalse(vehicle.contains("repair(Config.getInstance().repairSpeed)"),
                "bare-hand / free repair must be removed");

        String config = source("immersive_aircraft/config/Config.java");
        assertTrue(config.contains("@FloatConfigEntry(0.25f)") && config.contains("public float ironIngotRepairAmount"),
                "iron ingot repair amount must default to 25% (4 ingots for a full repair)");
        String lang = new String(Files.readAllBytes(Paths.get(
                "src/main/resources/assets/immersive_aircraft/lang/en_us.lang")), StandardCharsets.UTF_8);
        assertTrue(lang.contains("option.immersive_aircraft.ironIngotRepairAmount="));
    }
}
