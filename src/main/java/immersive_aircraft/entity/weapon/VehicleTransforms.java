package immersive_aircraft.entity.weapon;

import immersive_aircraft.entity.VehicleEntity;
import immersive_aircraft.util.math.Axis;
import immersive_aircraft.util.math.Matrix3f;
import immersive_aircraft.util.math.Matrix4f;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.lang.reflect.Field;
import java.lang.reflect.Method;

/**
 * Adapter between WP2's VehicleEntity transform methods and WP4's weapon math.
 * Uses the exact vehicle normal/transform matrices when present and falls back
 * to Euler yaw/pitch/roll derived from the entity's rotation fields.
 */
public final class VehicleTransforms {
    private static final Logger LOGGER = LogManager.getLogger();
    private static Method NORMAL_METHOD;
    private static Method FULL_METHOD;
    private static Method ROLL_METHOD;
    private static Field ADAPT_FIELD;
    private static boolean probed;

    private VehicleTransforms() {
    }

    private static synchronized void probe() {
        if (probed) {
            return;
        }
        probed = true;
        try {
            NORMAL_METHOD = VehicleEntity.class.getMethod("getVehicleNormalTransform");
        } catch (Exception e) {
            LOGGER.debug("[immersive_aircraft] VehicleEntity.getVehicleNormalTransform unavailable: {}", e.getMessage());
        }
        try {
            FULL_METHOD = VehicleEntity.class.getMethod("getVehicleTransform");
        } catch (Exception e) {
            LOGGER.debug("[immersive_aircraft] VehicleEntity.getVehicleTransform unavailable: {}", e.getMessage());
        }
        try {
            ROLL_METHOD = VehicleEntity.class.getMethod("getRoll");
        } catch (Exception e) {
            LOGGER.debug("[immersive_aircraft] VehicleEntity.getRoll unavailable: {}", e.getMessage());
        }
        try {
            ADAPT_FIELD = VehicleEntity.class.getField("adaptPlayerRotation");
        } catch (Exception e) {
            LOGGER.debug("[immersive_aircraft] VehicleEntity.adaptPlayerRotation unavailable: {}", e.getMessage());
        }
    }

    public static Matrix3f normalTransform(VehicleEntity entity) {
        probe();
        if (NORMAL_METHOD != null) {
            try {
                Object value = NORMAL_METHOD.invoke(entity);
                if (value instanceof Matrix3f) {
                    return ((Matrix3f) value).copy();
                }
                if (value instanceof Matrix4f) {
                    return ((Matrix4f) value).normalMatrix();
                }
            } catch (Exception e) {
                LOGGER.warn("[immersive_aircraft] Failed to read vehicle normal transform", e);
            }
        }
        return new Matrix3f().rotate(eulerRotation(entity.rotationYaw, entity.rotationPitch, roll(entity)));
    }

    public static Matrix4f fullTransform(VehicleEntity entity) {
        probe();
        if (FULL_METHOD != null) {
            try {
                Object value = FULL_METHOD.invoke(entity);
                if (value instanceof Matrix4f) {
                    return ((Matrix4f) value).copy();
                }
            } catch (Exception e) {
                LOGGER.warn("[immersive_aircraft] Failed to read vehicle transform", e);
            }
        }
        return new Matrix4f().rotate(eulerRotation(entity.rotationYaw, entity.rotationPitch, roll(entity)).quaternion());
    }

    public static float roll(VehicleEntity entity) {
        probe();
        if (ROLL_METHOD != null) {
            try {
                Object value = ROLL_METHOD.invoke(entity);
                if (value instanceof Float) {
                    return (Float) value;
                }
            } catch (Exception e) {
                LOGGER.debug("[immersive_aircraft] Failed to read vehicle roll", e);
            }
        }
        return 0.0f;
    }

    public static boolean adaptPlayerRotation(VehicleEntity entity) {
        probe();
        if (ADAPT_FIELD != null) {
            try {
                Object value = ADAPT_FIELD.get(entity);
                if (value instanceof Boolean) {
                    return (Boolean) value;
                }
            } catch (Exception e) {
                LOGGER.debug("[immersive_aircraft] Failed to read adaptPlayerRotation", e);
            }
        }
        return false;
    }

    /** Matches upstream Utils.fromXYZ(pitch, yaw, roll): R = Rz(roll) * Ry(yaw) * Rx(pitch). */
    public static Axis.Rotation eulerRotation(float yawDegrees, float pitchDegrees, float rollDegrees) {
        float toRadians = (float) Math.PI / 180.0f;
        return Axis.Rotation.fromXYZ(pitchDegrees * toRadians, yawDegrees * toRadians, rollDegrees * toRadians);
    }

    /** Transposes a pure-rotation 3x3 matrix (inverse of an orthonormal transform). */
    public static Matrix3f invertRotation(Matrix3f m) {
        Matrix3f inverted = new Matrix3f();
        inverted.m00 = m.m00; inverted.m01 = m.m10; inverted.m02 = m.m20;
        inverted.m10 = m.m01; inverted.m11 = m.m11; inverted.m12 = m.m21;
        inverted.m20 = m.m02; inverted.m21 = m.m12; inverted.m22 = m.m22;
        return inverted;
    }
}
