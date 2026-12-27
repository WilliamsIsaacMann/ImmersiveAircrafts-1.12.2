package immersive_aircraft.util.math;

/**
 * Pure-Java port of the JOML 1.10.5 Axis enum and rotation spec, for Minecraft 1.12.2.
 */
public enum Axis {
    XP(1.0f, 0.0f, 0.0f),
    YP(0.0f, 1.0f, 0.0f),
    ZP(0.0f, 0.0f, 1.0f),
    XN(-1.0f, 0.0f, 0.0f),
    YN(0.0f, -1.0f, 0.0f),
    ZN(0.0f, 0.0f, -1.0f);

    public final float x;
    public final float y;
    public final float z;

    Axis(float x, float y, float z) {
        this.x = x;
        this.y = y;
        this.z = z;
    }

    public Rotation rotationDegrees(float angleDegrees) {
        return rotationRadians(angleDegrees * ((float) Math.PI / 180.0f));
    }

    public Rotation rotationRadians(float angleRadians) {
        return new Rotation(this, angleRadians);
    }

    public static Rotation fromXYZ(float pitch, float yaw, float roll) {
        return Rotation.fromXYZ(pitch, yaw, roll);
    }

    /** Nested alias of the top-level Quaternionf for callers referencing Axis.Quaternionf. */
    public static class Quaternionf extends immersive_aircraft.util.math.Quaternionf {
        public Quaternionf() {
            super();
        }

        public Quaternionf(float x, float y, float z, float w) {
            super(x, y, z, w);
        }

        public Quaternionf(immersive_aircraft.util.math.Quaternionf source) {
            super(source);
        }
    }

    /**
     * A rotation specification accepted by {@link Matrix4f#rotate(Rotation)} and
     * {@link Matrix3f#rotate(Rotation)}. Backed by the equivalent JOML quaternion.
     */
    public static final class Rotation {
        public final Axis axis;
        public final float angle;
        public final immersive_aircraft.util.math.Quaternionf quaternion;

        private Rotation(Axis axis, float angleRadians) {
            this.axis = axis;
            this.angle = angleRadians;
            this.quaternion = new immersive_aircraft.util.math.Quaternionf()
                    .rotationAxis(axis.x, axis.y, axis.z, angleRadians);
        }

        private Rotation(immersive_aircraft.util.math.Quaternionf quaternion) {
            this.axis = null;
            this.angle = Float.NaN;
            this.quaternion = quaternion;
        }

        /** Intrinsic XYZ / extrinsic ZYX Euler rotation in radians, matching JOML rotationZYX(roll, yaw, pitch). */
        public static Rotation fromXYZ(float pitch, float yaw, float roll) {
            return new Rotation(new immersive_aircraft.util.math.Quaternionf().rotationZYX(roll, yaw, pitch));
        }

        public immersive_aircraft.util.math.Quaternionf quaternion() {
            return quaternion;
        }

        public Rotation copy() {
            return new Rotation(quaternion.copy());
        }

        @Override
        public boolean equals(Object obj) {
            if (this == obj) return true;
            if (!(obj instanceof Rotation)) return false;
            return quaternion.equals(((Rotation) obj).quaternion);
        }

        @Override
        public int hashCode() {
            return quaternion.hashCode();
        }

        @Override
        public String toString() {
            return "Rotation" + quaternion;
        }
    }
}
