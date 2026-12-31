package immersive_aircraft.entity;

import immersive_aircraft.config.Config;
import immersive_aircraft.entity.misc.Aerodynamics;
import immersive_aircraft.entity.misc.Trail;
import immersive_aircraft.entity.misc.TrailDescriptor;
import immersive_aircraft.item.upgrade.VehicleStat;
import immersive_aircraft.util.Utils;
import immersive_aircraft.util.math.Axis;
import immersive_aircraft.util.math.Matrix4f;
import immersive_aircraft.util.math.Vector3f;
import immersive_aircraft.util.math.Vector4f;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Abstract aircraft, performing basic lift, glide, wind and trail physics.
 * Ported verbatim from upstream AircraftEntity formulas.
 */
public abstract class AircraftEntity extends EngineVehicle {
    protected double lastY;
    public float inWaterLevel;

    /** Gradual, rate-limited pilot control state and takeoff climb-out lock. */
    private float yawInputSmoothed;
    private float pitchInputSmoothed;
    private float takeoffGroundY = Float.NaN;
    private boolean takeoffClimbComplete = true;
    private boolean takeoffClimbActive = false;

    public AircraftEntity(World world, boolean canExplodeOnCrash) {
        super(world, canExplodeOnCrash);
    }

    private List<Trail> trails = Collections.emptyList();

    public List<Trail> getTrails() {
        if (getVehicleData().getTrails().size() != trails.size()) {
            trails = new ArrayList<>(getVehicleData().getTrails().size());
            for (TrailDescriptor trail : getVehicleData().getTrails()) {
                trails.add(new Trail(trail.length(), trail.gray()));
            }
        }
        return trails;
    }

    protected float getBaseTrailWidth(Matrix4f transform, int index, TrailDescriptor trail) {
        return 1.0f;
    }

    private void recordTrail(Matrix4f transform, int index, TrailDescriptor trail) {
        Matrix4f t = new Matrix4f(transform);
        t.translate(trail.x(), trail.y(), trail.z());
        if (trail.rotate() != 0.0) {
            t.rotate(Axis.ZP.rotationDegrees(engineRotation.getSmooth() * trail.rotate()));
        }

        Vector4f p0 = mulXVec(t, -trail.size());
        Vector4f p1 = mulXVec(t, trail.size());

        float trailStrength = Math.max(0.0f, Math.min(1.0f, getBaseTrailWidth(t, index, trail)));
        getTrails().get(index).add(p0, p1, trailStrength);
    }

    private Vector4f mulXVec(Matrix4f mat, float x) {
        return mat.transform(new Vector4f(x, 0.0f, 0.0f, 1.0f));
    }

    @Override
    public void tick() {
        prevRoll = roll;
        if (onGround) {
            setZRot(roll * 0.9f);
        } else {
            setZRot(-pressingInterpolatedX.getSmooth() * getProperties().get(VehicleStat.ROLL_FACTOR)
                    * (1.0f - inWaterLevel));
        }

        if (Double.isNaN(motionX) || Double.isNaN(motionY) || Double.isNaN(motionZ)) {
            motionX = 0;
            motionY = 0;
            motionZ = 0;
            velocityChanged = true;
        }

        List<TrailDescriptor> trailDescriptors = getVehicleData().getTrails();
        if (!trailDescriptors.isEmpty()) {
            Matrix4f vehicleTransform = getVehicleTransform();
            for (int i = 0; i < trailDescriptors.size(); i++) {
                recordTrail(vehicleTransform, i, trailDescriptors.get(i));
            }
        }

        if (inWater) {
            inWaterLevel = Math.min(1.0f, inWaterLevel + 0.05f);
        } else {
            inWaterLevel = Math.max(0.0f, inWaterLevel - 0.05f);
        }

        super.tick();
    }

    protected void convertPower(Vec3d direction) {
        Vec3d velocity = new Vec3d(motionX, motionY, motionZ);
        double drag = Math.abs(direction.dotProduct(velocity.normalize()));
        Vec3d norm = velocity.normalize();
        float lift = getSteeringFactor(direction);
        Vec3d steered = new Vec3d(
                norm.x + (direction.x - norm.x) * lift,
                norm.y + (direction.y - norm.y) * lift,
                norm.z + (direction.z - norm.z) * lift);
        Vec3d result = steered.scale(velocity.length() * (drag * getProperties().get(VehicleStat.FRICTION)
                + (1.0 - getProperties().get(VehicleStat.FRICTION))));
        motionX = result.x;
        motionY = result.y;
        motionZ = result.z;
        velocityChanged = true;
    }

    protected float getLiftFactor(Vec3d direction) {
        return getProperties().get(VehicleStat.LIFT);
    }

    /** Fraction of lift-to-weight available for steering velocity toward the nose. */
    protected float getSteeringFactor(Vec3d direction) {
        return getLiftFactor(direction);
    }

    /** Aerodynamic lift-to-weight ratio, used for ground rolling resistance. */
    protected float getLiftRatio() {
        return 0.0f;
    }

    protected double getGlideAcceleration(Vec3d direction, double heightDifference) {
        return heightDifference * getProperties().get(VehicleStat.GLIDE_FACTOR) * (1.0 - Math.abs(direction.y));
    }

    @Override
    protected float getGroundDecay() {
        return Aerodynamics.groundDecay(getLiftRatio());
    }

    /**
     * 1.12.2 friction integration: on the ground, rolling resistance vanishes as lift
     * approaches weight; in free air, linear damping is kept tiny so quadratic
     * aerodynamic drag governs glide and top speed (instead of upstream's 0.995
     * per-tick linear decay, which dominated all aerodynamic forces).
     */
    @Override
    protected void applyFriction() {
        Vec3d velocity = new Vec3d(motionX, motionY, motionZ);
        float gravity = (float) getGravity();
        if (isInLava()) {
            gravity *= 0.125f;
            float decay = getLavaDecay();
            motionX = velocity.x * decay * getProperties().get(VehicleStat.HORIZONTAL_DECAY);
            motionY = velocity.y * decay * getProperties().get(VehicleStat.VERTICAL_DECAY) - gravity;
            motionZ = velocity.z * decay * getProperties().get(VehicleStat.HORIZONTAL_DECAY);
        } else if (inWater) {
            gravity *= 0.25f;
            float decay = getWaterDecay();
            motionX = velocity.x * decay * getProperties().get(VehicleStat.HORIZONTAL_DECAY);
            motionY = velocity.y * decay * getProperties().get(VehicleStat.VERTICAL_DECAY) - gravity;
            motionZ = velocity.z * decay * getProperties().get(VehicleStat.HORIZONTAL_DECAY);
        } else if (onGround) {
            float decay = isBeingRidden() ? getGroundDecay() : 0.75f;
            float hd = getProperties().get(VehicleStat.HORIZONTAL_DECAY);
            float vd = getProperties().get(VehicleStat.VERTICAL_DECAY);
            motionX = velocity.x * decay * hd;
            motionY = velocity.y * decay * vd - gravity;
            motionZ = velocity.z * decay * hd;
        } else {
            float air = Aerodynamics.AIR_LINEAR_DECAY;
            motionX = velocity.x * air;
            motionY = velocity.y * air - gravity;
            motionZ = velocity.z * air;
        }

        float decay = onGround ? getGroundDecay() : 1.0f;
        float rf = decay * getProperties().get(VehicleStat.ROTATION_DECAY);
        pressingInterpolatedX.decay(0.0f, 1.0f - rf);
        pressingInterpolatedZ.decay(0.0f, 1.0f - rf);
    }

    /** Hook for aerodynamic forces (lift, quadratic drag, rolling resistance). */
    protected void applyAerodynamics(Vec3d direction) {
    }

    /** True while the initial automatic takeoff climb holds manual pitch locked. */
    public boolean isTakeoffClimbActive() {
        return takeoffClimbActive;
    }

    /** True once the aircraft has passed the takeoff limit and manual up/down steering is unlocked. */
    public boolean isTakeoffClimbComplete() {
        return takeoffClimbComplete;
    }

    /** Hard speed ceiling and mid-air momentum floor for chunk-stream-friendly flight. */
    @Override
    protected void clampVehicleMotion() {
        double speed = Math.sqrt(motionX * motionX + motionY * motionY + motionZ * motionZ);
        if (speed > Aerodynamics.MAX_TOTAL_SPEED) {
            double scale = Aerodynamics.MAX_TOTAL_SPEED / speed;
            motionX *= scale;
            motionY *= scale;
            motionZ *= scale;
            velocityChanged = true;
        } else if (!onGround && getEnginePower() > 0.10f) {
            double horizontal = Math.hypot(motionX, motionZ);
            if (horizontal < Aerodynamics.MIN_AIR_MOMENTUM) {
                Vector3f forward = getForwardDirection();
                motionX = forward.x * Aerodynamics.MIN_AIR_MOMENTUM;
                motionZ = forward.z * Aerodynamics.MIN_AIR_MOMENTUM;
                velocityChanged = true;
            }
        }
    }

    @Override
    protected void updateController() {
        // Gradual, rate-limited steering: smoothed deflection + capped yaw/pitch rates
        // replace upstream's instant 5 deg/tick yaw and 4 deg/tick pitch jumps.
        yawInputSmoothed += (MathHelper.clamp(pressingInterpolatedX.getSmooth(), -1.0f, 1.0f)
                - yawInputSmoothed) * Aerodynamics.STEER_RESPONSE;
        pitchInputSmoothed += (MathHelper.clamp(pressingInterpolatedZ.getSmooth(), -1.0f, 1.0f)
                - pitchInputSmoothed) * Aerodynamics.STEER_RESPONSE;

        setYRot(rotationYaw - Aerodynamics.MAX_YAW_RATE * yawInputSmoothed);

        if (takeoffClimbActive) {
            // Below the takeoff limit: autopilot holds a gentle fixed climb,
            // ignoring manual up/down input until unlock conditions are met.
            setXRot(rotationPitch + (Aerodynamics.AUTO_CLIMB_PITCH - rotationPitch) * 0.06f);
        } else if (!onGround) {
            setXRot(rotationPitch + Aerodynamics.MAX_PITCH_RATE * pitchInputSmoothed);
            if (Math.abs(pitchInputSmoothed) < 0.05f) {
                setXRot(rotationPitch - rotationPitch * Aerodynamics.PITCH_AUTO_LEVEL);
            }
        }
        setXRot(MathHelper.clamp(rotationPitch, Aerodynamics.MAX_PITCH_UP, Aerodynamics.MAX_PITCH_DOWN)
                * (1.0f - getProperties().getAdditive(VehicleStat.STABILIZER)));
    }

    @Override
    protected void updateVelocity() {
        Vector3f direction = getForwardDirection();
        Vec3d forward = toVec3d(direction);

        float diff = (float) (lastY - posY);
        if (lastY != 0.0 && getProperties().get(VehicleStat.GLIDE_FACTOR) > 0 && diff != 0.0) {
            double accel = getGlideAcceleration(forward, diff);
            motionX += forward.x * accel;
            motionY += forward.y * accel;
            motionZ += forward.z * accel;
            velocityChanged = true;
        }
        lastY = (float) posY;

        convertPower(forward);

        applyFriction();

        applyAerodynamics(forward);

        if (onGround) {
            takeoffGroundY = (float) posY;
            takeoffClimbComplete = false;
            takeoffClimbActive = false;
        } else if (!takeoffClimbComplete) {
            float height = Double.isNaN(takeoffGroundY) ? 0.0f : (float) (posY - takeoffGroundY);
            double forwardSpeed = Math.max(0.0,
                    new Vec3d(motionX, motionY, motionZ).dotProduct(forward));
            if (!takeoffClimbActive) {
                takeoffClimbActive = true;
                immersive_aircraft.Main.LOGGER.info(
                        "[immersive_aircraft] takeoff climb-out active: manual pitch locked until speed>={} and height>={}",
                        Aerodynamics.TAKEOFF_UNLOCK_SPEED, Aerodynamics.TAKEOFF_UNLOCK_HEIGHT);
            }
            if (forwardSpeed >= Aerodynamics.TAKEOFF_UNLOCK_SPEED
                    && height >= Aerodynamics.TAKEOFF_UNLOCK_HEIGHT) {
                takeoffClimbComplete = true;
                takeoffClimbActive = false;
                immersive_aircraft.Main.LOGGER.info(
                        "[immersive_aircraft] takeoff climb-out complete: manual pitch unlocked (speed={}, height={})",
                        String.format(java.util.Locale.ROOT, "%.2f", forwardSpeed),
                        String.format(java.util.Locale.ROOT, "%.1f", height));
            }
        }

        if (onGround) {
            setXRot((rotationPitch + getProperties().get(VehicleStat.GROUND_PITCH)) * 0.9f
                    - getProperties().get(VehicleStat.GROUND_PITCH));
        } else if (!inWater) {
            Vector3f effect = getWindEffect();
            setXRot(rotationPitch + effect.x);
            setYRot(rotationYaw + effect.z);

            float offsetStrength = 0.005f;
            motionX += effect.x * offsetStrength;
            motionZ += effect.z * offsetStrength;
            velocityChanged = true;
        }
    }

    @Override
    public void chill() {
        super.chill();
        lastY = 0.0f;
    }

    public float getWindStrength() {
        float sensitivity = getProperties().get(VehicleStat.WIND);
        // Upstream 1.21.1 AircraftEntity.getWindStrength() crosses these fields:
        // thundering = level().getRainLevel, raining = level().getThunderLevel.
        // Kept 1:1 for identical wind config behaviour.
        float thundering = world.rainingStrength;
        float raining = world.thunderingStrength;
        float weather = (float) ((Config.getInstance().windClearWeather
                + new Vec3d(motionX, motionY, motionZ).length())
                + thundering * Config.getInstance().windThunderWeather
                + raining * Config.getInstance().windRainWeather);
        return weather * sensitivity;
    }

    public Vector3f getWindEffect() {
        float wind = getWindStrength();
        float mass = Math.max(0.001f, getProperties().get(VehicleStat.MASS));
        float nx = (float) (Utils.cosNoise(ticksExisted / 20.0 / mass) * wind);
        float nz = (float) (Utils.cosNoise(ticksExisted / 21.0 / mass) * wind);
        return new Vector3f(nx, 0.0f, nz);
    }
}
