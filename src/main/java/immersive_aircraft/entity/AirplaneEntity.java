package immersive_aircraft.entity;

import immersive_aircraft.client.AircraftInput;
import immersive_aircraft.client.KeyBindings;
import immersive_aircraft.entity.misc.DamagePerformance;
import immersive_aircraft.entity.misc.DamageWobble;
import immersive_aircraft.item.upgrade.VehicleStat;
import immersive_aircraft.util.math.Vector3f;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

/**
 * Implements airplane-like physics and acceleration towards the forward vector.
 * All constants and formulas match upstream AirplaneEntity verbatim.
 */
public abstract class AirplaneEntity extends AircraftEntity {
    private static final float ENGINE_THRUST_SCALE = 1.25f;
    private static final float ENGINE_SPEED_TO_MAX_SPEED = 500.0f;

    private float previousThrottle;

    public AirplaneEntity(World world, boolean canExplodeOnCrash) {
        super(world, canExplodeOnCrash);
    }

    @Override
    public boolean useAirplaneControls() {
        return true;
    }

    @Override
    protected double getGlideAcceleration(Vec3d direction, double heightDifference) {
        double limit = Math.max(0.0, getGravity()) * Math.abs(direction.y);
        return MathHelper.clamp(super.getGlideAcceleration(direction, heightDifference), -limit, limit);
    }

    /** 1.12.2 equivalent of upstream getDefaultGravity(): 0.04f * (1 - lift). */
    @Override
    protected double getGravity() {
        Vec3d direction = toVec3d(getForwardDirection());
        // Ground lift stays fully compensated so a broken plane can still take off at
        // full speed; airborne lift weakens progressively so doing nothing makes the
        // damaged plane sink and the pilot must actively steer to stay aloft.
        double lift = Math.min(1.0d, getLiftEfficiency(direction, 1.0 - Math.abs(direction.y)));
        if (!onGround) {
            lift *= DamagePerformance.airborneLiftFactor(getHealth());
        }
        return (1.0 - lift) * 0.04d;
    }

    @Override
    protected float getLiftFactor(Vec3d direction) {
        return (float) (super.getLiftFactor(direction) * getLiftEfficiency(direction, 1.0));
    }

    private double getLiftEfficiency(Vec3d direction, double speedFactor) {
        Vec3d velocity = new Vec3d(motionX, motionY, motionZ);
        double forwardSpeed = Math.max(0.0, direction.dotProduct(velocity));
        Vec3d normalized = velocity.lengthSquared() > 1.0E-7 ? velocity.normalize() : Vec3d.ZERO;
        double alignment = MathHelper.clamp(direction.dotProduct(normalized), 0.0, 1.0);
        return Math.min(1.0, forwardSpeed * getProperties().get(VehicleStat.LIFT) * 10.0 * speedFactor)
                * alignment * DamagePerformance.liftFactor(getHealth());
    }

    protected float getBrakeFactor() {
        return getProperties().get(VehicleStat.BRAKE_FACTOR);
    }

    @Override
    protected void updateController() {
        if (!isBeingRidden()) {
            return;
        }

        super.updateController();

        // engine control
        float throttle = world.isRemote ? immersive_aircraft.client.VehicleClientInput.airplaneThrottle() : -1;
        float brake = Math.max(0, -movementY);
        if (throttle > 0 || (throttle == 0 && previousThrottle > 0)) {
            brake = immersive_aircraft.client.VehicleClientInput.airplaneBrake();
            setEngineTarget(Math.max(0, throttle - brake));
        } else if (movementY != 0) {
            previousThrottle = 0;
            setEngineTarget(MathHelper.clamp(getEngineTarget() + 0.1f * movementY, 0.0f, 1.0f));
        }
        if (throttle >= 0) {
            previousThrottle = throttle;
        }
        if (brake > 0) {
            float factor = (float) (1.0 + brake * (getBrakeFactor() - 1.0));
            motionX *= factor;
            motionY *= factor;
            motionZ *= factor;
            velocityChanged = true;
        }

        Vector3f direction = getForwardDirection();

        // speed (10% calmer unboosted baseline, decaying smoothly with damage to 20% at zero health)
        float performance = DamagePerformance.speedFactor(getHealth());
        float engineSpeed = getProperties().get(VehicleStat.ENGINE_SPEED);
        float thrust = (float) (Math.pow(getEnginePower(), 2.0) * engineSpeed * ENGINE_THRUST_SCALE) * performance;
        float maxSpeed = engineSpeed * ENGINE_SPEED_TO_MAX_SPEED * performance;
        if (maxSpeed > 0.0f) {
            double forwardSpeed = Math.max(0.0,
                    new Vec3d(motionX, motionY, motionZ).dotProduct(toVec3d(direction))) * 20.0;
            thrust *= (float) MathHelper.clamp((1.0 - forwardSpeed / maxSpeed) / 0.25, 0.0, 1.0);
        }
        if (onGround) {
            thrust *= 0.75f;
        }
        if (onGround && getEngineTarget() < 1.0) {
            thrust = getProperties().get(VehicleStat.PUSH_SPEED)
                    / (1.0f + (float) new Vec3d(motionX, motionY, motionZ).length() * 5.0f)
                    * pressingInterpolatedZ.getSmooth() * (1.0f - getEnginePower()) * performance;
        }

        // accelerate (nose-up thrust weakens with damage but keeps a slow-climb floor)
        Vector3f acceleration = direction.copy().mul(thrust);
        if (acceleration.y > 0.0f) {
            acceleration.y *= DamagePerformance.climbFactor(getHealth());
        }
        motionX += acceleration.x;
        motionY += acceleration.y;
        motionZ += acceleration.z;
        // Pulling up always has some aerodynamic effect, even at low speed, but it is
        // strictly weaker than gravity until real forward-speed lift takes over.
        // S (pull) is negative on upstream AircraftInput.axis(push, pull), so negate it.
        float pullInput = MathHelper.clamp(-pressingInterpolatedZ.getSmooth(), 0.0f, 1.0f);
        if (pullInput > 0.0f) {
            double forwardSpeed = Math.max(0.0,
                    new Vec3d(motionX, motionY, motionZ).dotProduct(toVec3d(direction)));
            motionY += DamagePerformance.pullUpLift(getHealth(), forwardSpeed, pullInput);
        }
        // Damaged airframes sink harder while airborne; the pilot must pull up to fight back.
        if (!onGround) {
            motionY -= DamageWobble.downwardSinkAcceleration(getHealth());
        }
        velocityChanged = true;
    }
}
