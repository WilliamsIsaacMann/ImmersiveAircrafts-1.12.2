package immersive_aircraft.entity.misc;

import net.minecraft.util.math.MathHelper;

/**
 * Progressive performance loss as an aircraft is damaged, plus the slightly
 * calmer unboosted baseline speed requested for the 1.12.2 biplane port.
 *
 * <p>All formulas are pure so they can be tested without a running world.
 * Health is the upstream normalized {@code 0.0..1.0} vehicle health. Structural
 * tolerances are graded with {@link #DAMAGE_TOLERANCE}: light damage (down to
 * 80% health) leaves full lift and climb authority, while heavier damage degrades
 * speed only slightly (to 85% of healthy speed at zero health), slows tilt/control
 * response and climb authority, and progressively slows the propeller and engine
 * spool-up. Full pitch range remains reachable at any damage, just more slowly.</p>
 */
public final class DamagePerformance {
    /** Unboosted cruise and thrust are 10% slower than upstream 1.7.0. */
    public static final float BASE_SPEED_FACTOR = 0.90f;
    /** At zero health the aircraft still retains 85% of its healthy speed. */
    public static final float MIN_HEALTH_SPEED = 0.85f;
    /** Compensates lift for the 10% calmer cruise so a healthy plane still reaches takeoff lift. */
    public static final float TAKEOFF_LIFT_COMPENSATION = 1.0f / 0.85f;
    /** Health at or above this value keeps full structural performance (mild-damage tolerance). */
    public static final float DAMAGE_TOLERANCE = 0.80f;
    /** Yaw/pitch/roll authority at zero health: still wobbly, but controllable. */
    public static final float MIN_HEALTH_CONTROL = 0.45f;
    /** Climb-authority floor at zero health: a wreck still lifts slowly, never zero. */
    public static final float MIN_HEALTH_CLIMB = 0.30f;
    /** Pitch rotation rate at zero health: full tilt is still reachable, just 5x slower. */
    public static final float MIN_HEALTH_TILT_RATE = 0.20f;
    /** Extra airborne lift loss on a complete wreck (airborne gravity-only; ground takeoff unchanged). */
    public static final float AIRBORNE_LIFT_LOSS = 0.45f;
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

    /** Health-only speed scale, 1.0 at full (or mildly damaged) health down to 0.85 at zero health. */
    public static float healthSpeed(float currentHealth) {
        return MIN_HEALTH_SPEED + (1.0f - MIN_HEALTH_SPEED) * integrity(currentHealth);
    }

    /**
     * Engine spool-up slowdown from damage: 1x until mild-damage tolerance, rising to
     * 4x at zero health. Multiplying {@code enginePower.setSteps(...)} by this value
     * makes the propeller take longer to reach full power as the airframe breaks down.
     */
    public static float startupDelayFactor(float currentHealth) {
        return 1.0f + 3.0f * (1.0f - integrity(currentHealth));
    }

    /**
     * Visible propeller animation speed factor: 1x healthy, down to 0.55x at zero health.
     */
    public static float propellerFactor(float currentHealth) {
        return 0.55f + 0.45f * integrity(currentHealth);
    }

    /** Engine thrust and top speed scale, including the 10% calmer baseline. */
    public static float speedFactor(float currentHealth) {
        return BASE_SPEED_FACTOR * healthSpeed(currentHealth);
    }

    /** Booster thrust keeps its full healthy strength but still fades on a wreck. */
    public static float boostFactor(float currentHealth) {
        return healthSpeed(currentHealth);
    }

    /**
     * Lift coefficient compensation for the slightly lower top speed of a damaged plane:
     * {@code comp / healthSpeed} makes the achievable maximum cruise speed saturate
     * aerodynamic lift at EVERY health level, so a broken biplane still lifts off the
     * ground once it reaches full speed (more slowly, via {@link #climbFactor} and the
     * reduced {@link #tiltRateFactor}), instead of being stuck on the runway.
     */
    public static float liftFactor(float currentHealth) {
        return TAKEOFF_LIFT_COMPENSATION / healthSpeed(currentHealth);
    }

    /**
     * Upward thrust from a nose-up attitude degrades linearly with integrity but keeps
     * a positive {@link #MIN_HEALTH_CLIMB} floor so a damaged plane still climbs slowly.
     */
    public static float climbFactor(float currentHealth) {
        float t = integrity(currentHealth);
        return TAKEOFF_LIFT_COMPENSATION * (MIN_HEALTH_CLIMB + (1.0f - MIN_HEALTH_CLIMB) * t);
    }

    /**
     * Airborne-only aerodynamic lift retention: 1.0 while healthy or mildly damaged,
     * falling quadratically to {@code 1 - AIRBORNE_LIFT_LOSS} (0.55) on a wreck. Applied
     * ONLY in the air to gravity cancellation so the damaged plane loses lift and must be
     * actively flown, while {@link #liftFactor} still guarantees broken-runway takeoff at
     * full speed (ground gravity stays lift-saturated).
     */
    public static float airborneLiftFactor(float currentHealth) {
        float d = 1.0f - health(currentHealth);
        return 1.0f - AIRBORNE_LIFT_LOSS * d * d;
    }

    /** Steering and roll authority scale, down to 45% at zero health. */
    public static float controlFactor(float currentHealth) {
        return MIN_HEALTH_CONTROL + (1.0f - MIN_HEALTH_CONTROL) * integrity(currentHealth);
    }

    /**
     * Pitch/tilt rate multiplier: 1x healthy down to {@link #MIN_HEALTH_TILT_RATE} on
     * a wreck. The full upstream pitch range remains reachable at any damage; it simply
     * takes progressively longer to get there, while climb force stays weak via
     * {@link #climbFactor}.
     */
    public static float tiltRateFactor(float currentHealth) {
        return MIN_HEALTH_TILT_RATE + (1.0f - MIN_HEALTH_TILT_RATE) * integrity(currentHealth);
    }

    /**
     * Gentle upward lift from pulling up, available at any forward speed but always weaker
     * than gravity so a slow plane still sinks while nose-up. Fades out as real aerodynamic
     * lift takes over near takeoff speed; weakens with damage but keeps a small non-zero
     * floor on a wreck (still strictly below gravity).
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
