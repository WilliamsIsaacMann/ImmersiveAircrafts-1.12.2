package immersive_aircraft.entity;

import immersive_aircraft.config.Config;
import immersive_aircraft.entity.misc.DamagePerformance;
import immersive_aircraft.entity.misc.DamageWobble;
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
                    * (1.0f - inWaterLevel) * DamagePerformance.controlFactor(getHealth()));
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
        float lift = getLiftFactor(direction);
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

    protected double getGlideAcceleration(Vec3d direction, double heightDifference) {
        return heightDifference * getProperties().get(VehicleStat.GLIDE_FACTOR)
                * (1.0 - Math.abs(direction.y)) * DamagePerformance.liftFactor(getHealth());
    }

    @Override
    protected float getGroundDecay() {
        float gravity = MathHelper.clamp((float) getGravity() / 0.04f, 0.0f, 1.0f);
        float upgrade = Math.min(1.0f, getProperties().get(VehicleStat.ACCELERATION) * 0.5f);
        return (super.getGroundDecay() * gravity + (1.0f - gravity)) * (1.0f - upgrade) + upgrade;
    }

    private float lastWobblePitch;
    private float lastWobbleYaw;
    private float lastWobbleRoll;
    private int wobbleAirborneTicks;
    private double wobbleTakeoffGroundY;
    private boolean wobbleTakeoffArmed;
    private float wobbleIntensity;

    @Override
    protected void updateController() {
        float control = DamagePerformance.controlFactor(getHealth());
        setYRot(rotationYaw - getProperties().get(VehicleStat.YAW_SPEED) * pressingInterpolatedX.getSmooth() * control);

        if (!onGround) {
            // Full upstream pitch range at any damage; damage only slows how fast it tilts.
            setXRot(rotationPitch + getProperties().get(VehicleStat.PITCH_SPEED)
                    * pressingInterpolatedZ.getSmooth() * DamagePerformance.tiltRateFactor(getHealth()));
        }
        setXRot(rotationPitch * (1.0f - getProperties().getAdditive(VehicleStat.STABILIZER)));
        applyDamageWobble();
    }

    /**
     * Real (not render-only) wobble: perturbs the entity's actual pitch, yaw and roll
     * while airborne and damaged, so thrust direction, lift and the pilot's camera all
     * follow the wobble. Applied as a delta from the previous tick's wave so it oscillates
     * around the commanded attitude instead of accumulating drift; exactly zero on the
     * ground and at full health.
     *
     * <p>Takeoff gating: onGround flickers false during a fast runway roll as upward
     * thrust briefly wins over gravity, which previously snapped full wobble on right at
     * liftoff while the plane was still skimming the ground. Wobble now arms only after
     * {@link DamageWobble#TAKEOFF_HOLD_TICKS} consecutive airborne ticks AND
     * {@link DamageWobble#TAKEOFF_CLEARANCE_BLOCKS} blocks of clearance above the last
     * ground height, then eases in from zero over {@link DamageWobble#WOBBLE_BLEND_TICKS}
     * ticks so it never pops violently at takeoff.</p>
     */
    private void applyDamageWobble() {
        if (onGround) {
            wobbleTakeoffGroundY = posY;
            wobbleAirborneTicks = 0;
            wobbleTakeoffArmed = false;
            wobbleIntensity = 0.0f;
            clearDamageWobble();
            return;
        }

        wobbleAirborneTicks++;
        if (!wobbleTakeoffArmed
                && DamageWobble.takeoffClear(wobbleAirborneTicks, posY - wobbleTakeoffGroundY)) {
            wobbleTakeoffArmed = true;
            wobbleIntensity = 0.0f;
        }

        float damage = 1.0f - MathHelper.clamp(getHealth(), 0.0f, 1.0f);
        if (wobbleTakeoffArmed && damage > 0.001f) {
            wobbleIntensity = DamageWobble.blendStrength(wobbleIntensity, true);
            double t = world.getTotalWorldTime() / 20.0d;
            // Positive pitch is nose down in 1.12.2: DamageWobble adds a damage-scaled
            // downward bias so the pilot has to hold pull-up to fight the sinking nose.
            float pitch = DamageWobble.pitchDegrees(getHealth(), t) * wobbleIntensity;
            float yaw = DamageWobble.yawDegrees(getHealth(), t) * wobbleIntensity;
            float roll = DamageWobble.rollDegrees(getHealth(), t) * wobbleIntensity;
            setXRot(rotationPitch + (pitch - lastWobblePitch));
            setYRot(rotationYaw + (yaw - lastWobbleYaw));
            setZRot(getRoll() + (roll - lastWobbleRoll));
            lastWobblePitch = pitch;
            lastWobbleYaw = yaw;
            lastWobbleRoll = roll;
        } else {
            wobbleIntensity = 0.0f;
            clearDamageWobble();
        }
    }

    /** Removes any residual wobble delta and resets its trackers (ground / healthy / pre-takeoff). */
    private void clearDamageWobble() {
        if (lastWobblePitch != 0.0f || lastWobbleYaw != 0.0f || lastWobbleRoll != 0.0f) {
            setXRot(rotationPitch - lastWobblePitch);
            setYRot(rotationYaw - lastWobbleYaw);
            setZRot(getRoll() - lastWobbleRoll);
            lastWobblePitch = 0.0f;
            lastWobbleYaw = 0.0f;
            lastWobbleRoll = 0.0f;
        }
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
