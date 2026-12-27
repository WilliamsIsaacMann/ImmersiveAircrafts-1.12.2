package immersive_aircraft.util.math;

/**
 * Pure-Java port of the JOML 1.10.5 Quaternionf semantics for Minecraft 1.12.2.
 */
public class Quaternionf {
    public float x;
    public float y;
    public float z;
    public float w;

    public Quaternionf() {
        this(0.0f, 0.0f, 0.0f, 1.0f);
    }

    public Quaternionf(float x, float y, float z, float w) {
        this.x = x;
        this.y = y;
        this.z = z;
        this.w = w;
    }

    public Quaternionf(Quaternionf source) {
        this(source.x, source.y, source.z, source.w);
    }

    public float x() { return x; }
    public float y() { return y; }
    public float z() { return z; }
    public float w() { return w; }

    public Quaternionf set(float x, float y, float z, float w) {
        this.x = x;
        this.y = y;
        this.z = z;
        this.w = w;
        return this;
    }

    public Quaternionf identity() {
        return set(0.0f, 0.0f, 0.0f, 1.0f);
    }

    /** Right-hand rotation about an arbitrary normalized axis by {@code angle} radians. */
    public Quaternionf rotationAxis(float x, float y, float z, float angle) {
        float halfAngle = angle * 0.5f;
        float s = (float) Math.sin(halfAngle);
        this.w = (float) Math.cos(halfAngle);
        this.x = x * s;
        this.y = y * s;
        this.z = z * s;
        return this;
    }

    /**
     * JOML rotationZYX(z, y, x): intrinsic rotations X then Y then Z, i.e. R = Rz * Ry * Rx.
     * Used by Utils.fromXYZ(roll, yaw, pitch) via rotationZYX(roll, yaw, pitch).
     */
    public Quaternionf rotationZYX(float z, float y, float x) {
        float sinz = (float) Math.sin(z * 0.5f);
        float cosz = (float) Math.cos(z * 0.5f);
        float siny = (float) Math.sin(y * 0.5f);
        float cosy = (float) Math.cos(y * 0.5f);
        float sinx = (float) Math.sin(x * 0.5f);
        float cosx = (float) Math.cos(x * 0.5f);
        this.w = cosz * cosy * cosx + sinz * siny * sinx;
        this.x = cosz * cosy * sinx - sinz * siny * cosx;
        this.y = cosz * siny * cosx + sinz * cosy * sinx;
        this.z = sinz * cosy * cosx - cosz * siny * sinx;
        return this;
    }

    public Quaternionf mul(Quaternionf other) {
        float x = this.x, y = this.y, z = this.z, w = this.w;
        float ox = other.x, oy = other.y, oz = other.z, ow = other.w;
        return set(
                w * ox + x * ow + y * oz - z * oy,
                w * oy - x * oz + y * ow + z * ox,
                w * oz + x * oy - y * ox + z * ow,
                w * ow - x * ox - y * oy - z * oz
        );
    }

    public Quaternionf normalize() {
        return mulScalar(1.0f / (float) Math.sqrt(x * x + y * y + z * z + w * w));
    }

    public Quaternionf mulScalar(float s) {
        this.x *= s;
        this.y *= s;
        this.z *= s;
        this.w *= s;
        return this;
    }

    public Quaternionf copy() {
        return new Quaternionf(this);
    }

    @Override
    public boolean equals(Object obj) {
        if (this == obj) return true;
        if (!(obj instanceof Quaternionf)) return false;
        Quaternionf other = (Quaternionf) obj;
        return Float.compare(x, other.x) == 0 && Float.compare(y, other.y) == 0
                && Float.compare(z, other.z) == 0 && Float.compare(w, other.w) == 0;
    }

    @Override
    public int hashCode() {
        int result = Float.hashCode(x);
        result = 31 * result + Float.hashCode(y);
        result = 31 * result + Float.hashCode(z);
        result = 31 * result + Float.hashCode(w);
        return result;
    }

    @Override
    public String toString() {
        return "(" + x + ", " + y + ", " + z + ", " + w + ")";
    }
}
