package immersive_aircraft.entity.misc;

import net.minecraft.util.math.MathHelper;

/**
 * Periodic random engine power loss for damaged biplanes (round 40).
 *
 * <p>Every {@link #FAILURE_INTERVAL_TICKS} (400 ticks = 20 seconds at 20 TPS), a
 * damaged aircraft ({@code health < DAMAGE_TOLERANCE}) rolls for an engine cut. The
 * chance starts at {@link #BASE_FAILURE_CHANCE} (70%) when the plane first becomes
 * broken and rises to {@link #MAX_FAILURE_CHANCE} (95%) as structural integrity
 * drops to zero. Healthy planes never suffer a random cut. When a cut happens the
 * server drops engine target and power to zero and requires the pilot to release
 * and re-enable the engine manually.</p>
 */
public final class EngineFailureLogic {
    /** 20 seconds at 20 ticks/second. */
    public static final int FAILURE_INTERVAL_TICKS = 400;
    /** Failure chance at the onset of structural damage (70%). */
    public static final float BASE_FAILURE_CHANCE = 0.70f;
    /** Failure chance on a completely wrecked plane (95%). */
    public static final float MAX_FAILURE_CHANCE = 0.95f;

    private EngineFailureLogic() {
    }

    /** Random engine-cut chance for the given normalized health, 0 when healthy. */
    public static float failureChance(float currentHealth) {
        if (Float.isNaN(currentHealth) || currentHealth >= DamagePerformance.DAMAGE_TOLERANCE) {
            return 0.0f;
        }
        float damageFraction = 1.0f - MathHelper.clamp(
                currentHealth / DamagePerformance.DAMAGE_TOLERANCE, 0.0f, 1.0f);
        return BASE_FAILURE_CHANCE + (MAX_FAILURE_CHANCE - BASE_FAILURE_CHANCE) * damageFraction;
    }
}
