package immersive_aircraft.entity.misc;

import net.minecraft.util.math.MathHelper;

/**
 * Airborne damage wobble for the 1.12.2 biplane.
 *
 * <p>All values are pure functions of normalized damage ({@code 1 - health}) and the
 * world clock so they can be unit-tested without a running world. Positive pitch is
 * NOSE DOWN in 1.12.2 ({@code VehicleEntity.getVehicleTransform} rotates
 * {@code Axis.XP} by {@code rotationPitch}), so the pitch bias is a genuine downward
 * force that grows quadratically with damage: a badly damaged plane repeatedly pushes
 * its nose down and the pilot has to hold S (pull up) to fight back. At full health
 * and on the ground every output is exactly zero.</p>
 */
public final class DamageWobble {
    /** Peak mean nose-down pitch bias (degrees) on a complete wreck. */
    public static final float MAX_DOWNWARD_PITCH_BIAS_DEGREES = 14.0f;
    /** Random pitch oscillation amplitude (degrees) at full damage. */
    public static final float MAX_PITCH_AMPLITUDE_DEGREES = 6.0f;
    /** Random yaw oscillation amplitude (degrees) at full damage. */
    public static final float MAX_YAW_AMPLITUDE_DEGREES = 2.5f;
    /** Random roll oscillation amplitude (degrees) at full damage. */
    public static final float MAX_ROLL_AMPLITUDE_DEGREES = 6.5f;
    /** Extra downward sink acceleration at full damage as a fraction of vanilla gravity. */
    public static final float MAX_DOWNWARD_SINK_FRACTION = 0.90f;

    /** Blocks above the takeoff ground needed before damage wobble may begin. */
    public static final double TAKEOFF_CLEARANCE_BLOCKS = 2.0d;
    /** Consecutive airborne ticks required before wobble may begin (guards ground-roll onGround flicker). */
    public static final int TAKEOFF_HOLD_TICKS = 10;
    /** Ticks for the wobble to fade in from zero after takeoff (and the per-tick blend step). */
    public static final int WOBBLE_BLEND_TICKS = 20;
    public static final float WOBBLE_BLEND_STEP = 1.0f / WOBBLE_BLEND_TICKS;

    private DamageWobble() {
    }

    /**
     * True only once the aircraft has stayed airborne for {@link #TAKEOFF_HOLD_TICKS}
     * consecutive ticks and climbed at least {@link #TAKEOFF_CLEARANCE_BLOCKS} above
     * the last ground height it touched. This keeps runway bumps and the initial
     * liftoff skim completely wobble-free.
     */
    public static boolean takeoffClear(int consecutiveAirborneTicks, double clearanceBlocks) {
        return consecutiveAirborneTicks >= TAKEOFF_HOLD_TICKS
                && !Double.isNaN(clearanceBlocks)
                && clearanceBlocks >= TAKEOFF_CLEARANCE_BLOCKS;
    }

    /**
     * Moves the wobble blend strength one tick toward 1 (active) or 0 (inactive),
     * so wobble eases in after takeoff instead of snapping on at full amplitude.
     */
    public static float blendStrength(float current, boolean active) {
        float target = active ? 1.0f : 0.0f;
        float c = Float.isNaN(current) ? 0.0f : MathHelper.clamp(current, 0.0f, 1.0f);
        if (c < target) {
            return Math.min(target, c + WOBBLE_BLEND_STEP);
        }
        if (c > target) {
            return Math.max(target, c - WOBBLE_BLEND_STEP);
        }
        return c;
    }

    private static float damage(float currentHealth) {
        if (Float.isNaN(currentHealth)) {
            return 0.0f;
        }
        return 1.0f - MathHelper.clamp(currentHealth, 0.0f, 1.0f);
    }

    /**
     * Mean nose-down pitch bias in degrees; starts immediately on light damage
     * ({@code 0.25*d}) and grows steeply toward 14 degrees on a wreck ({@code 0.75*d*d}),
     * so an unattended damaged plane naturally lowers its nose and dives.
     */
    public static float downwardPitchBiasDegrees(float currentHealth) {
        float d = damage(currentHealth);
        return MAX_DOWNWARD_PITCH_BIAS_DEGREES * (0.25f * d + 0.75f * d * d);
    }

    /** Total pitch wobble in degrees (positive = nose down), including the downward bias. */
    public static float pitchDegrees(float currentHealth, double timeSeconds) {
        float d = damage(currentHealth);
        return downwardPitchBiasDegrees(currentHealth)
                + (float) (d * (2.0d + 4.0d * d) * Math.sin(timeSeconds * 5.1d + 1.2d));
    }

    /** Yaw wobble in degrees. */
    public static float yawDegrees(float currentHealth, double timeSeconds) {
        float d = damage(currentHealth);
        return (float) (d * (1.0d + 1.5d * d) * Math.sin(timeSeconds * 3.7d + 0.6d));
    }

    /** Roll wobble in degrees. */
    public static float rollDegrees(float currentHealth, double timeSeconds) {
        float d = damage(currentHealth);
        return (float) (d * (3.0d + 3.5d * d)
                * (Math.sin(timeSeconds * 7.3d) + 0.35d * Math.sin(timeSeconds * 11.7d)));
    }

    /**
     * Extra downward acceleration (blocks/tick^2) applied only while airborne and damaged,
     * so an increasingly broken airframe loses altitude faster and demands counter-pull.
     * Always strictly smaller than gravity so even a wreck can still climb at full speed.
     */
    public static double downwardSinkAcceleration(float currentHealth) {
        float d = damage(currentHealth);
        return DamagePerformance.GRAVITY * MAX_DOWNWARD_SINK_FRACTION * d * d;
    }
}
