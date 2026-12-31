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

    @Override
    protected void updateController() {
        setYRot(rotationYaw - getProperties().get(VehicleStat.YAW_SPEED) * pressingInterpolatedX.getSmooth());

        if (!onGround) {
            setXRot(rotationPitch + getProperties().get(VehicleStat.PITCH_SPEED) * pressingInterpolatedZ.getSmooth());
        }
        setXRot(rotationPitch * (1.0f - getProperties().getAdditive(VehicleStat.STABILIZER)));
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
