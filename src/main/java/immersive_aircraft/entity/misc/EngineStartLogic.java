package immersive_aircraft.entity.misc;

/**
 * Pure, testable rules for damaged-engine starts and failed-start stalls.
 *
 * <p>A healthy engine (health {@code >= DamagePerformance.DAMAGE_TOLERANCE}) always
 * fires on the first attempt. A damaged engine may fail its first try: it spools up,
 * the aircraft briefly flies, then the engine cuts out after {@link #stallTicks(float)}
 * ticks. The second attempt succeeds 95% of the time and the third always works,
 * so a damaged biplane remains recoverable without ever leaving the player stranded.
 * All randomness is supplied by the caller as a uniform {@code 0..1} roll; this
 * class itself has no Minecraft or world dependencies.</p>
 */
public final class EngineStartLogic {
    /** Chance of a successful first attempt at zero health. */
    public static final float FIRST_TRY_BASE_CHANCE = 0.15f;
    /** Health-dependent first-try chance span, reaching 0.80 at the damage tolerance. */
    public static final float FIRST_TRY_HEALTH_SPAN = 0.65f;
    /** Second attempt success probability. */
    public static final float SECOND_TRY_CHANCE = 0.95f;
    /** Third and later attempts always succeed. */
    public static final float THIRD_TRY_CHANCE = 1.0f;
    /** Ticks a failed first start runs before stalling, at full health / mild damage. */
    public static final int MIN_STALL_TICKS = 40;
    /** Extra stall ticks added at zero health (40 + 60 = 100 ticks = 5 s). */
    public static final int EXTRA_STALL_TICKS = 60;

    private EngineStartLogic() {
    }

    private static float clamp01(float value) {
        return value < 0.0f ? 0.0f : value > 1.0f ? 1.0f : value;
    }

    /**
     * Probability that engine start {@code attempt} succeeds at {@code currentHealth}.
     *
     * @param attempt 1-based attempt within the current start cycle
     * @param currentHealth normalized vehicle health {@code 0..1}
     * @return success probability {@code 0..1}
     */
    public static float chanceOfSuccess(int attempt, float currentHealth) {
        if (attempt <= 0 || Float.isNaN(currentHealth)) {
            return 1.0f;
        }
        if (currentHealth >= DamagePerformance.DAMAGE_TOLERANCE) {
            return 1.0f;
        }
        if (attempt == 1) {
            return FIRST_TRY_BASE_CHANCE
                    + FIRST_TRY_HEALTH_SPAN * clamp01(currentHealth / DamagePerformance.DAMAGE_TOLERANCE);
        }
        if (attempt == 2) {
            return SECOND_TRY_CHANCE;
        }
        return THIRD_TRY_CHANCE;
    }

    /**
     * Ticks the aircraft keeps running after a failed start before the engine cuts out.
     * More damage gives a longer spool-up/flight window before the stall (40..100 ticks).
     */
    public static int stallTicks(float currentHealth) {
        if (Float.isNaN(currentHealth)) {
            return MIN_STALL_TICKS;
        }
        float damage = 1.0f - clamp01(currentHealth / DamagePerformance.DAMAGE_TOLERANCE);
        return MIN_STALL_TICKS + (int) Math.round(EXTRA_STALL_TICKS * damage);
    }

    /** Damage-scaled engine spool-up delay, delegated to {@link DamagePerformance}. */
    public static float startupDelayFactor(float currentHealth) {
        return DamagePerformance.startupDelayFactor(currentHealth);
    }

    /** Damage-scaled propeller rotation speed, delegated to {@link DamagePerformance}. */
    public static float propellerFactor(float currentHealth) {
        return DamagePerformance.propellerFactor(currentHealth);
    }
}
