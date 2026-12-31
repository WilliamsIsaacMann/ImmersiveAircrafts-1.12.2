package immersive_aircraft.entity.misc;

/**
 * Pure-Java aerodynamic model for the 1.12.2 biplane port.
 *
 * <p>User-requested runway and handling targets (round 26):
 * <ul>
 *   <li>Full-throttle takeoff without a booster requires ~200 blocks of runway.</li>
 *   <li>Full-throttle takeoff with the fastest firework booster requires ~70 blocks.</li>
 *   <li>Acceleration builds progressively over the whole ground roll up to true
 *       flying speed; lift is a quadratic function of airspeed and angle of attack,
 *       with stall, induced/parasitic drag, propeller thrust lapse and rolling
 *       friction proportional to the normal force (weight minus lift).</li>
 * </ul>
 *
 * <p>All forces are expressed in blocks/tick^2 so they plug directly into the 1.12.2
 * {@code motionX/Y/Z} integration. The entity hooks call these exact methods and
 * {@link #simulateRunway(float, int, float)} mirrors their tick order, so the JUnit
 * suite verifies the shipped runway behaviour without a Minecraft runtime.</p>
 */
public final class Aerodynamics {
    /** Baseline downward acceleration (blocks/tick^2), unchanged from upstream. */
    public static final float GRAVITY = 0.04f;

    /** Multiplier on {@code VehicleStat.ENGINE_SPEED} for full-power static thrust. */
    public static final float ENGINE_THRUST_SCALE = 3.60f;

    /**
     * Airspeed (blocks/tick) at which propeller thrust has lapsed to zero.
     * Real propellers lose thrust as forward speed rises; combined with quadratic
     * drag this caps cruise at ~2.95 blocks/tick (~59 blocks/s) unboosted.
     */
    public static final float PROP_MAX_SPEED = 3.3f;

    /** Upstream on-ground propeller efficiency factor. */
    public static final float GROUND_THRUST_FACTOR = 0.75f;

    /** Rocket booster thrust in blocks/tick^2 at full burn (0.05 * 0.60). */
    public static final float BOOST_THRUST = 0.030f;

    /** Firework booster ticks corresponding to full rocket thrust. */
    public static final float BOOST_FULL_TICKS = 100.0f;

    /** Wing incidence at neutral pitch (radians, ~6.9 degrees). */
    public static final float INCIDENCE = 0.12f;

    /** Lift coefficient slope (per radian): CL = 1 at α = 0.12 rad. */
    public static final float CL_SLOPE = 1.0f / 0.12f;

    /** Maximum lift coefficient before stall. */
    public static final float CL_MAX = 1.3f;

    /** Critical angle of attack (radians, ~16 degrees) where the wing stalls. */
    public static final float STALL_ANGLE = 0.28f;

    /** Fraction of CL lost by α = STALL_ANGLE + 0.25 rad. */
    public static final float STALL_CL_LOSS = 0.6f;

    /**
     * Lift force scale: at V = 2.4 blocks/tick and CL = 1 the wing produces
     * exactly gravity (0.04 blocks/tick^2) -> rotation speed (~2.27 blocks/tick with ground authority).
     */
    public static final float LIFT_SCALE = GRAVITY / (2.4f * 2.4f);

    /** Parasitic (form + skin friction) drag coefficient, quadratic in airspeed. */
    public static final float DRAG_PARASITIC = 0.00045f;

    /** Induced drag coefficient (proportional to CL^2 * v^2). */
    public static final float DRAG_INDUCED = 0.00032f;

    /** Rolling resistance coefficient of the landing gear, scaled by normal force. */
    public static final float ROLLING_FRICTION = 0.008f;

    /** Total linear velocity retention per tick in free air (small numerical damping). */
    public static final float AIR_LINEAR_DECAY = 0.9986f;

    /** Extra elevator/rotation authority on the ground at rotation speed (radians). */
    public static final float GROUND_ROTATION_AUTHORITY = 0.02f;

    /** Minimum effective ground wing angle of attack (radians). */
    public static final float GROUND_AOA_MIN = INCIDENCE - 0.04f;

    /** Maximum effective airborne angle of attack magnitude (radians). */
    public static final float AIRBORNE_AOA_MAX = 0.45f;

    /** Minimum effective airborne angle of attack magnitude (radians). */
    public static final float AIRBORNE_AOA_MIN = -0.25f;

    /** Lift ratio below which velocity is not yet steered toward the nose. */
    public static final float STEER_START = 0.6f;

    /** Gradual control deflection: input smoothing per tick (~1.25 s to full deflection). */
    public static final float STEER_RESPONSE = 0.04f;

    /** Maximum yaw rate in degrees/tick (~24 deg/s at full deflection). */
    public static final float MAX_YAW_RATE = 1.2f;

    /** Maximum pitch rate in degrees/tick (~14 deg/s at full deflection). */
    public static final float MAX_PITCH_RATE = 0.70f;

    /** Neutral pitch auto-leveling rate per tick when pitch input is released. */
    public static final float PITCH_AUTO_LEVEL = 0.05f;

    /** Nose-up / nose-down limits (1.12.2 convention: negative pitch = nose up). */
    public static final float MAX_PITCH_UP = -18.0f;
    public static final float MAX_PITCH_DOWN = 20.0f;

    /** Fixed gentle climb pitch during the locked takeoff climb-out phase. */
    public static final float AUTO_CLIMB_PITCH = -5.0f;

    /** Manual up/down steering unlocks only after reaching this airspeed and height above takeoff. */
    public static final float TAKEOFF_UNLOCK_SPEED = 2.60f;
    public static final float TAKEOFF_UNLOCK_HEIGHT = 12.0f;

    /** Hard ceiling on total velocity (blocks/tick) for chunk-stream-friendly speed. */
    public static final float MAX_TOTAL_SPEED = 3.50f;

    /** Minimum forward airspeed floor when the engine is running (prevents mid-air dead stops). */
    public static final float MIN_AIR_MOMENTUM = 1.00f;

    private Aerodynamics() {
    }

    /** Flight speed (blocks/tick) where level wings (CL = 1) generate exactly weight. */
    public static float takeoffSpeed() {
        return (float) Math.sqrt(GRAVITY / (LIFT_SCALE * (INCIDENCE + GROUND_ROTATION_AUTHORITY) * CL_SLOPE));
    }

    /** 1.12.2 control convention: positive pitch is nose down, negative pitch is nose up. */
    public static float noseUpSine(float pitchDegrees) {
        return (float) -Math.sin(Math.toRadians(pitchDegrees));
    }

    public static float clamp(float value, float min, float max) {
        return value < min ? min : (value > max ? max : value);
    }

    /** Lift coefficient with a soft post-stall collapse. */
    public static float liftCoefficient(float angleOfAttack) {
        float cl = Math.min(CL_MAX, angleOfAttack * CL_SLOPE);
        if (angleOfAttack > STALL_ANGLE) {
            float over = Math.min(1.0f, (angleOfAttack - STALL_ANGLE) / 0.25f);
            cl *= 1.0f - STALL_CL_LOSS * over;
        }
        return cl;
    }

    /** Aerodynamic lift in blocks/tick^2 for forward airspeed and lift coefficient. */
    public static float liftForce(double forwardSpeed, float cl) {
        return (float) (LIFT_SCALE * forwardSpeed * forwardSpeed * cl);
    }

    /** Ratio of lift to weight, clamped to [0, 1]. */
    public static float liftRatio(double forwardSpeed, float cl) {
        return clamp(liftForce(forwardSpeed, cl) / GRAVITY, 0.0f, 1.0f);
    }

    /** Parasitic drag in blocks/tick^2 (acts opposite the velocity vector). */
    public static float parasiticDrag(double speed) {
        return (float) (DRAG_PARASITIC * speed * speed);
    }

    /** Induced drag in blocks/tick^2 (acts opposite the velocity vector). */
    public static float inducedDrag(double speed, float cl) {
        return (float) (DRAG_INDUCED * speed * speed * cl * cl);
    }

    /** Propeller thrust lapse: 1 at rest, 0 at {@link #PROP_MAX_SPEED}. */
    public static float propellerEfficiency(double forwardSpeed) {
        return clamp(1.0f - (float) forwardSpeed / PROP_MAX_SPEED, 0.0f, 1.0f);
    }

    /** Full-power engine thrust in blocks/tick^2 (before ground efficiency). */
    public static float engineThrust(float enginePower, float engineSpeed, double forwardSpeed, boolean onGround) {
        float thrust = enginePower * enginePower * engineSpeed * ENGINE_THRUST_SCALE
                * propellerEfficiency(forwardSpeed);
        return onGround ? thrust * GROUND_THRUST_FACTOR : thrust;
    }

    /** Rocket booster thrust, fixed at full burn regardless of extra firework duration. */
    public static float boostThrust(int boostTicks) {
        return BOOST_THRUST * clamp(boostTicks / BOOST_FULL_TICKS, 0.0f, 1.0f);
    }

    /**
     * Ground rolling friction multiplier applied to horizontal motion:
     * proportional to the normal force (weight - lift), vanishing at rotation.
     */
    public static float groundRollingRetention(float lift) {
        float normal = clamp(1.0f - lift / GRAVITY, 0.0f, 1.0f);
        return 1.0f - ROLLING_FRICTION * normal;
    }

    /** Ground decay factor used by {@code AircraftEntity.getGroundDecay()}. */
    public static float groundDecay(float liftRatio) {
        return 1.0f - ROLLING_FRICTION * (1.0f - liftRatio);
    }

    /** Velocity steering toward the nose only becomes effective near flying speed. */
    public static float steeringFactor(float liftRatio) {
        return clamp((liftRatio - STEER_START) / (1.0f - STEER_START), 0.0f, 1.0f);
    }

    /** Effective ground angle of attack: elevator authority grows with v^2. */
    public static float groundAngleOfAttack(double forwardSpeed) {
        float authority = clamp((float) ((forwardSpeed / 2.4f) * (forwardSpeed / 2.4f)),
                0.0f, 1.0f);
        // Pitch raises the nose visually, while tailplane downforce caps effective wing AoA
        // until aerodynamic elevator authority exists (prevents low-speed stall rotation).
        return clamp(INCIDENCE + GROUND_ROTATION_AUTHORITY * authority,
                GROUND_AOA_MIN, INCIDENCE + GROUND_ROTATION_AUTHORITY);
    }

    /** Effective airborne angle of attack from pitch and flight path angle. */
    public static float airborneAngleOfAttack(float pitchSine, float velocityYSine) {
        float raw = (float) Math.asin(clamp(pitchSine - velocityYSine, -1.0f, 1.0f)) + INCIDENCE;
        return clamp(raw, AIRBORNE_AOA_MIN, AIRBORNE_AOA_MAX);
    }

    /** Result of a pure-Java runway simulation. */
    public static final class RunwayResult {
        public final int liftoffTick;
        public final double liftoffDistance;
        public final double liftoffSpeed;
        public final double maxSpeed;
        public final boolean airborne;

        public RunwayResult(int liftoffTick, double liftoffDistance, double liftoffSpeed,
                            double maxSpeed, boolean airborne) {
            this.liftoffTick = liftoffTick;
            this.liftoffDistance = liftoffDistance;
            this.liftoffSpeed = liftoffSpeed;
            this.maxSpeed = maxSpeed;
            this.airborne = airborne;
        }
    }

    /**
     * Pure-Java 1:1 mirror of the entity tick integration order, used for JUnit
     * runway verification. All forces come from the static methods above.
     *
     * @param engineSpeed biplane {@code engineSpeed} stat (0.0275)
     * @param boostTicks firework booster duration in ticks (0 = no boost)
     * @return measured ground roll and speeds
     */
    public static RunwayResult simulateRunway(float engineSpeed, int boostTicks) {
        float horizontalDecay = 0.995f;
        float verticalDecay = 0.995f;
        float friction = 0.001f;
        float engineSteps = 20.0f;

        double z = 0.0, y = 0.0, vy = 0.0, vz = 0.0;
        boolean onGround = true;
        float enginePowerSmooth = 0.0f;
        int liftoffTick = -1;
        double liftoffDistance = -1.0, liftoffSpeed = 0.0, maxSpeed = 0.0;

        for (int tick = 0; tick < 1200; tick++) {
            // EngineVehicle.tick(): enginePower.update(target=1)
            enginePowerSmooth += (1.0f - enginePowerSmooth) / engineSteps;
            float enginePower = enginePowerSmooth;
            float noseUp = 0.0f; // level controls: hands-off full-throttle takeoff

            double speed = Math.hypot(vy, vz);
            double forward = Math.max(0.0, vy * noseUp + vz);
            float cl = liftCoefficient(onGround ? groundAngleOfAttack(forward) : INCIDENCE);
            float lift = liftForce(forward, cl);
            float liftRatio = liftRatio(forward, cl);
            float steer = steeringFactor(liftRatio);

            // AircraftEntity.convertPower(forward)
            if (speed > 1.0E-6) {
                double ny = vy / speed + (noseUp - vy / speed) * steer;
                double nz = vz / speed + (1.0 - vz / speed) * steer;
                double nlen = Math.hypot(ny, nz);
                if (nlen > 1.0E-6) {
                    double align = Math.max(0.0, Math.min(1.0, noseUp * (vy / speed) + vz / speed));
                    double vnew = speed * (align * friction + (1.0 - friction));
                    vy = ny / nlen * vnew;
                    vz = nz / nlen * vnew;
                }
            }

            // InventoryVehicleEntity.applyFriction() with AircraftEntity overrides
            if (onGround) {
                float decay = groundDecay(liftRatio);
                vy = vy * decay * verticalDecay - GRAVITY;
                vz *= decay * horizontalDecay;
            } else {
                vy = vy * AIR_LINEAR_DECAY - GRAVITY;
                vz *= AIR_LINEAR_DECAY;
            }

            // AirplaneEntity.applyAerodynamics(forward)
            speed = Math.hypot(vy, vz);
            forward = Math.max(0.0, vy * noseUp + vz);
            cl = liftCoefficient(onGround ? groundAngleOfAttack(forward) : INCIDENCE);
            lift = liftForce(forward, cl);
            vy += lift;
            if (speed > 1.0E-6) {
                float drag = parasiticDrag(speed) + inducedDrag(speed, cl);
                float scale = drag / (float) speed;
                vy -= vy * scale;
                vz -= vz * scale;
            }
            if (onGround) {
                vz *= groundRollingRetention(lift);
            }

            // VehicleEntity.tick(): applyBoost()
            if (boostTicks > 0 && tick < boostTicks) {
                vz += boostThrust(boostTicks - tick);
            }

            // AirplaneEntity.updateController(): engine thrust
            float thrust = engineThrust(enginePower, engineSpeed, forward, onGround);
            vz += thrust;

            speed = Math.hypot(vy, vz);
            if (speed > MAX_TOTAL_SPEED) {
                vy *= MAX_TOTAL_SPEED / speed;
                vz *= MAX_TOTAL_SPEED / speed;
                speed = MAX_TOTAL_SPEED;
            }
            if (speed > maxSpeed) {
                maxSpeed = speed;
            }

            // Entity.move()
            y += vy;
            z += vz;
            if (y <= 0.005 && vy <= 0.0) {
                y = 0.0;
                vy = 0.0;
                onGround = true;
            } else {
                onGround = false;
                if (liftoffTick < 0) {
                    liftoffTick = tick;
                    liftoffDistance = z;
                    liftoffSpeed = speed;
                }
            }
            if (liftoffTick >= 0 && tick > liftoffTick + 200) {
                break;
            }
        }
        return new RunwayResult(liftoffTick, liftoffDistance, liftoffSpeed, maxSpeed, liftoffTick >= 0);
    }
}
