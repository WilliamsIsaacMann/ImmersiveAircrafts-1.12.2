package immersive_aircraft.entity.misc;

import net.minecraft.util.math.MathHelper;

/**
 * Progressive performance loss as an aircraft is damaged, plus the slightly
 * calmer unboosted baseline speed requested for the 1.12.2 biplane port.
 *
 * <p>All formulas are pure so they can be tested without a running world.
 * Health is the upstream normalized {@code 0.0..1.0} vehicle health. Structural
 * tolerances are graded with {@link #DAMAGE_TOLERANCE}: light damage (down to
 * 80% health) leaves enough lift and climb authority to pull the biplane up,
 * while heavier damage progressively degrades speed, lift, climb and control
 * until a wreck at zero health has only 20% of its healthy speed and no lift.</p>
 */
public final class DamagePerformance {
    /** Unboosted cruise and thrust are 10% slower than upstream 1.7.0. */
    public static final float BASE_SPEED_FACTOR = 0.90f;
    /** At zero health the aircraft retains 20% of its healthy speed. */
    public static final float MIN_HEALTH_SPEED = 0.20f;
    /** Compensates lift for the 10% calmer cruise so a healthy plane still reaches takeoff lift. */
    public static final float TAKEOFF_LIFT_COMPENSATION = 1.0f / 0.85f;
    /** Health at or above this value keeps full structural performance (mild-damage tolerance). */
    public static final float DAMAGE_TOLERANCE = 0.80f;
    /** Yaw/pitch/roll authority at zero health. */
    public static final float MIN_HEALTH_CONTROL = 0.20f;
    /** Upstream airplane gravity coefficient; pull-up lift is always capped below this. */
    public static final double GRAVITY = 0.04d;
    /** At zero forward speed, a full pull-up supplies up to 35% of gravity as upward lift. */
    public static final float LOW_SPEED_PULL_UP_LIFT_FRACTION = 0.35f;
    /** Hard ceiling: pull-up lift can never exceed 50% of falling acceleration. */
    public static final float MAX_PULL_UP_LIFT_FRACTION_OF_GRAVITY = 0.50f;
    /** Forward speed (blocks/tick) where upstream aerodynamic lift already saturates at full health. */
    public static final float PULL_UP_ASSIST_FADE_SPEED =
            1.0f / (0.15f * 10.0f * TAKEOFF_LIFT_COMPENSATION);

    private DamagePerformance() {
    }

    private static float health(float value) {
        if (Float.isNaN(value)) {
            return 1.0f;
        }
        return MathHelper.clamp(value, 0.0f, 1.0f);
    }

    /** Structural integrity {@code 0..1} after the mild-damage tolerance window. */
    private static float integrity(float currentHealth) {
        return MathHelper.clamp(health(currentHealth) / DAMAGE_TOLERANCE, 0.0f, 1.0f);
    }

    /** Health-only speed scale, 1.0 at full (or mildly damaged) health down to 0.20 at zero health. */
    public static float healthSpeed(float currentHealth) {
        return MIN_HEALTH_SPEED + (1.0f - MIN_HEALTH_SPEED) * integrity(currentHealth);
    }

    /** Engine thrust and top speed scale, including the 10% calmer baseline. */
    public static float speedFactor(float currentHealth) {
        return BASE_SPEED_FACTOR * healthSpeed(currentHealth);
    }

    /** Booster thrust keeps its full healthy strength but still fades on a wreck. */
    public static float boostFactor(float currentHealth) {
        return healthSpeed(currentHealth);
    }

    /** Lift and glide efficiency degrade as integrity^1.5 (0 at zero health). */
    public static float liftFactor(float currentHealth) {
        float t = integrity(currentHealth);
        return TAKEOFF_LIFT_COMPENSATION * t * (float) Math.sqrt(t);
    }

    /** Upward thrust from pulling up degrades linearly with integrity, so a wreck cannot climb. */
    public static float climbFactor(float currentHealth) {
        return TAKEOFF_LIFT_COMPENSATION * integrity(currentHealth);
    }

    /** Steering and roll authority scale, down to 20% at zero health. */
    public static float controlFactor(float currentHealth) {
        return MIN_HEALTH_CONTROL + (1.0f - MIN_HEALTH_CONTROL) * integrity(currentHealth);
    }

    /**
     * Gentle upward lift from pulling up, available at any forward speed but always weaker
     * than gravity so a slow plane still sinks while nose-up. Fades out as real aerodynamic
     * lift takes over near takeoff speed; collapses with damage so a wreck cannot levitate.
     *
     * @param forwardSpeed forward component of velocity in blocks/tick
     * @param pullInput    positive pitch-up control input (0..1)
     * @return upward acceleration in blocks/tick^2
     */
    public static double pullUpLift(float currentHealth, double forwardSpeed, float pullInput) {
        if (!Float.isFinite(pullInput) || !Double.isFinite(forwardSpeed) || pullInput <= 0.0f) {
            return 0.0d;
        }
        double fade = 1.0d - MathHelper.clamp(
                (float) Math.max(0.0d, forwardSpeed) / PULL_UP_ASSIST_FADE_SPEED, 0.0f, 1.0f);
        double assist = GRAVITY * LOW_SPEED_PULL_UP_LIFT_FRACTION
                * MathHelper.clamp(pullInput, 0.0f, 1.0f) * climbFactor(currentHealth) * fade;
        return Math.min(assist, GRAVITY * MAX_PULL_UP_LIFT_FRACTION_OF_GRAVITY);
    }
}
