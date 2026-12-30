package immersive_aircraft.entity.weapon;

import immersive_aircraft.entity.VehicleEntity;
import immersive_aircraft.util.math.Axis;
import immersive_aircraft.util.math.Matrix3f;
import immersive_aircraft.util.math.Matrix4f;

/**
 * Adapter between the vehicle's transform API and the weapon math.
 * Calls VehicleEntity's transform methods directly (the old reflective probes
 * only looked for methods/fields on the wrong class or silently swallowed
 * failures); null entities fall back to identity.
 */
public final class VehicleTransforms {
    private VehicleTransforms() {
    }

    public static Matrix3f normalTransform(VehicleEntity entity) {
        if (entity != null) {
            return entity.getVehicleNormalTransform().copy();
        }
        return new Matrix3f();
    }

    public static Matrix4f fullTransform(VehicleEntity entity) {
        if (entity != null) {
            return entity.getVehicleTransform().copy();
        }
        return new Matrix4f();
    }

    public static float roll(VehicleEntity entity) {
        return entity == null ? 0.0f : entity.getRoll();
    }

    public static boolean adaptPlayerRotation(VehicleEntity entity) {
        return entity == null ? false : entity.adaptPlayerRotation;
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
