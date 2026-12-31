package immersive_aircraft.entity;

import immersive_aircraft.entity.misc.Aerodynamics;
import immersive_aircraft.item.upgrade.VehicleStat;
import immersive_aircraft.util.math.Vector3f;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

/**
 * Implements airplane-like physics and acceleration towards the forward vector.
 *
 * <p>Upstream formulas are preserved for controls, brakes and ground push, while
 * the thrust lapse, lift, stall, induced/parasitic drag and rolling resistance
 * now come from {@link Aerodynamics} so that full throttle needs ~200 blocks of
 * runway and the fastest firework booster ~70 blocks to reach flying speed.</p>
 */
public abstract class AirplaneEntity extends AircraftEntity {
    private float previousThrottle;
    private float currentLiftRatio;
    private float currentAngleOfAttack;

    public AirplaneEntity(World world, boolean canExplodeOnCrash) {
        super(world, canExplodeOnCrash);
    }

    @Override
    public boolean useAirplaneControls() {
        return true;
    }

    @Override
    protected double getGlideAcceleration(Vec3d direction, double heightDifference) {
        double limit = Math.max(0.0, Aerodynamics.GRAVITY) * Math.abs(direction.y);
        return MathHelper.clamp(super.getGlideAcceleration(direction, heightDifference), -limit, limit);
    }

    /** Gravity is constant weight; lift is computed aerodynamically from airspeed and AoA. */
    @Override
    protected double getGravity() {
        return Aerodynamics.GRAVITY;
    }

    @Override
    protected float getLiftRatio() {
        return currentLiftRatio;
    }

    public float getAerodynamicLiftRatio() {
        return currentLiftRatio;
    }

    public float getAerodynamicAngleOfAttack() {
        return currentAngleOfAttack;
    }

    @Override
    protected float getLiftFactor(Vec3d direction) {
        return currentLiftRatio;
    }

    @Override
    protected float getSteeringFactor(Vec3d direction) {
        Vec3d velocity = new Vec3d(motionX, motionY, motionZ);
        double forwardSpeed = Math.max(0.0, direction.dotProduct(velocity));
        double speed = velocity.length();
        float cl = computeLiftCoefficient(direction, forwardSpeed, speed);
        return Aerodynamics.steeringFactor(Aerodynamics.liftRatio(forwardSpeed, cl));
    }

    private float computeLiftCoefficient(Vec3d direction, double forwardSpeed, double speed) {
        float aoa;
        if (onGround) {
            aoa = Aerodynamics.groundAngleOfAttack(forwardSpeed);
        } else {
            float velocityYSine = speed > 1.0E-6 ? (float) (motionY / speed) : 0.0f;
            aoa = Aerodynamics.airborneAngleOfAttack((float) direction.y, velocityYSine);
        }
        currentAngleOfAttack = aoa;
        return Aerodynamics.liftCoefficient(aoa);
    }

    /**
     * Applies aerodynamic lift, quadratic parasitic/induced drag and rolling
     * resistance proportional to the normal force. Called once per tick after
     * {@code applyFriction()} and before thrust/boost.
     */
    @Override
    protected void applyAerodynamics(Vec3d direction) {
        Vec3d velocity = new Vec3d(motionX, motionY, motionZ);
        double speed = velocity.length();
        double forwardSpeed = Math.max(0.0, direction.dotProduct(velocity));
        float cl = computeLiftCoefficient(direction, forwardSpeed, speed);
        float lift = Aerodynamics.liftForce(forwardSpeed, cl);
        currentLiftRatio = Aerodynamics.liftRatio(forwardSpeed, cl);

        motionY += lift;

        if (speed > 1.0E-6) {
            float drag = Aerodynamics.parasiticDrag(speed) + Aerodynamics.inducedDrag(speed, cl);
            float scale = drag / (float) speed;
            motionX -= motionX * scale;
            motionY -= motionY * scale;
            motionZ -= motionZ * scale;
        }

        if (onGround) {
            float retention = Aerodynamics.groundRollingRetention(lift);
            motionX *= retention;
            motionZ *= retention;
        }
        velocityChanged = true;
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
        Vec3d forward = toVec3d(direction);
        double forwardSpeed = Math.max(0.0, new Vec3d(motionX, motionY, motionZ).dotProduct(forward));

        // Propeller thrust lapses smoothly with airspeed; quadratic aerodynamic drag
        // and the lapse together set the true maximum speed over the full runway.
        float engineSpeed = getProperties().get(VehicleStat.ENGINE_SPEED);
        float thrust = Aerodynamics.engineThrust(getEnginePower(), engineSpeed, forwardSpeed, onGround);

        if (onGround && getEngineTarget() < 1.0) {
            thrust = getProperties().get(VehicleStat.PUSH_SPEED)
                    / (1.0f + (float) new Vec3d(motionX, motionY, motionZ).length() * 5.0f)
                    * pressingInterpolatedZ.getSmooth() * (1.0f - getEnginePower());
        }

        // accelerate
        Vector3f acceleration = direction.copy().mul(thrust);
        motionX += acceleration.x;
        motionY += acceleration.y;
        motionZ += acceleration.z;
        velocityChanged = true;
    }
}
