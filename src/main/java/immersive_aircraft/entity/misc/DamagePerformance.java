package immersive_aircraft.entity.misc;

import net.minecraft.util.math.MathHelper;

/**
 * Progressive performance loss as an aircraft is damaged, plus the slightly
 * calmer unboosted baseline speed requested for the 1.12.2 biplane port.
 *
 * <p>All formulas are pure so they can be tested without a running world.
 * Health is the upstream normalized {@code 0.0..1.0} vehicle health.</p>
 */
public final class DamagePerformance {
    /** Unboosted cruise and thrust are 10% slower than upstream 1.7.0. */
    public static final float BASE_SPEED_FACTOR = 0.90f;
    /** At zero health the aircraft retains 20% of its healthy speed. */
    public static final float MIN_HEALTH_SPEED = 0.20f;
    /** Compensates lift for the 10% calmer cruise so a healthy plane still reaches takeoff lift. */
    public static final float TAKEOFF_LIFT_COMPENSATION = 1.0f / 0.85f;
    /** Yaw/pitch/roll authority decays gradually with structural damage. */
    public static final float MIN_HEALTH_CONTROL = 0.20f;

    private DamagePerformance() {
    }

    private static float health(float value) {
        if (Float.isNaN(value)) {
            return 1.0f;
        }
        return MathHelper.clamp(value, 0.0f, 1.0f);
    }

    /** Health-only speed scale, 1.0 at full health down to 0.20 at zero health. */
    public static float healthSpeed(float currentHealth) {
        return MIN_HEALTH_SPEED + (1.0f - MIN_HEALTH_SPEED) * health(currentHealth);
    }

    /** Engine thrust and top speed scale, including the 10% calmer baseline. */
    public static float speedFactor(float currentHealth) {
        return BASE_SPEED_FACTOR * healthSpeed(currentHealth);
    }

    /** Booster thrust keeps its full healthy strength but still fades on a wreck. */
    public static float boostFactor(float currentHealth) {
        return healthSpeed(currentHealth);
    }

    /** Lift and glide efficiency collapse quadratically with damage (0 at zero health). */
    public static float liftFactor(float currentHealth) {
        float h = health(currentHealth);
        return TAKEOFF_LIFT_COMPENSATION * h * h;
    }

    /** Upward thrust from pulling up collapses with lift, so a wreck cannot climb. */
    public static float climbFactor(float currentHealth) {
        return liftFactor(currentHealth);
    }

    /** Steering and roll authority scale, down to 20% at zero health. */
    public static float controlFactor(float currentHealth) {
        return MIN_HEALTH_CONTROL + (1.0f - MIN_HEALTH_CONTROL) * health(currentHealth);
    }
}
