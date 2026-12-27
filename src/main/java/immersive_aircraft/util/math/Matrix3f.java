package immersive_aircraft.util.math;

import java.util.Arrays;

/**
 * Pure-Java port of the JOML 1.10.5 Matrix3f semantics for Minecraft 1.12.2.
 * Column-major storage: float[] layout [m00, m10, m20, m01, m11, m21, m02, m12, m22].
 */
public class Matrix3f {
    public float m00, m01, m02;
    public float m10, m11, m12;
    public float m20, m21, m22;

    public Matrix3f() {
        identity();
    }

    public Matrix3f(Matrix3f source) {
        set(source);
    }

    public Matrix3f identity() {
        m00 = 1.0f; m01 = 0.0f; m02 = 0.0f;
        m10 = 0.0f; m11 = 1.0f; m12 = 0.0f;
        m20 = 0.0f; m21 = 0.0f; m22 = 1.0f;
        return this;
    }

    public Matrix3f set(Matrix3f source) {
        m00 = source.m00; m01 = source.m01; m02 = source.m02;
        m10 = source.m10; m11 = source.m11; m12 = source.m12;
        m20 = source.m20; m21 = source.m21; m22 = source.m22;
        return this;
    }

    /** Extracts the upper-left 3x3 rotation/scale block of a column-major Matrix4f. */
    public Matrix3f set(Matrix4f source) {
        m00 = source.m00; m01 = source.m01; m02 = source.m02;
        m10 = source.m10; m11 = source.m11; m12 = source.m12;
        m20 = source.m20; m21 = source.m21; m22 = source.m22;
        return this;
    }

    public float[] get(float[] dest) {
        dest[0] = m00; dest[1] = m10; dest[2] = m20;
        dest[3] = m01; dest[4] = m11; dest[5] = m21;
        dest[6] = m02; dest[7] = m12; dest[8] = m22;
        return dest;
    }

    public Matrix3f set(float[] source) {
        m00 = source[0]; m10 = source[1]; m20 = source[2];
        m01 = source[3]; m11 = source[4]; m21 = source[5];
        m02 = source[6]; m12 = source[7]; m22 = source[8];
        return this;
    }

    public Matrix3f rotate(Axis.Rotation rotation) {
        return rotate(rotation.quaternion);
    }

    public Matrix3f rotate(Quaternionf q) {
        float x = q.x, y = q.y, z = q.z, w = q.w;
        float x2 = x + x, y2 = y + y, z2 = z + z;
        float xx = x * x2, xy = x * y2, xz = x * z2;
        float yy = y * y2, yz = y * z2, zz = z * z2;
        float wx = w * x2, wy = w * y2, wz = w * z2;
        float m00 = this.m00, m01 = this.m01, m02 = this.m02;
        float m10 = this.m10, m11 = this.m11, m12 = this.m12;
        float m20 = this.m20, m21 = this.m21, m22 = this.m22;
        this.m00 = m00 * (1.0f - (yy + zz)) + m10 * (xy + wz) + m20 * (xz - wy);
        this.m01 = m01 * (1.0f - (yy + zz)) + m11 * (xy + wz) + m21 * (xz - wy);
        this.m02 = m02 * (1.0f - (yy + zz)) + m12 * (xy + wz) + m22 * (xz - wy);
        this.m10 = m00 * (xy - wz) + m10 * (1.0f - (xx + zz)) + m20 * (yz + wx);
        this.m11 = m01 * (xy - wz) + m11 * (1.0f - (xx + zz)) + m21 * (yz + wx);
        this.m12 = m02 * (xy - wz) + m12 * (1.0f - (xx + zz)) + m22 * (yz + wx);
        this.m20 = m00 * (xz + wy) + m10 * (yz - wx) + m20 * (1.0f - (xx + yy));
        this.m21 = m01 * (xz + wy) + m11 * (yz - wx) + m21 * (1.0f - (xx + yy));
        this.m22 = m02 * (xz + wy) + m12 * (yz - wx) + m22 * (1.0f - (xx + yy));
        return this;
    }

    /** this = this * right, in JOML column-major convention. */
    public Matrix3f mul(Matrix3f right) {
        float nm00 = m00 * right.m00 + m10 * right.m01 + m20 * right.m02;
        float nm01 = m01 * right.m00 + m11 * right.m01 + m21 * right.m02;
        float nm02 = m02 * right.m00 + m12 * right.m01 + m22 * right.m02;
        float nm10 = m00 * right.m10 + m10 * right.m11 + m20 * right.m12;
        float nm11 = m01 * right.m10 + m11 * right.m11 + m21 * right.m12;
        float nm12 = m02 * right.m10 + m12 * right.m11 + m22 * right.m12;
        float nm20 = m00 * right.m20 + m10 * right.m21 + m20 * right.m22;
        float nm21 = m01 * right.m20 + m11 * right.m21 + m21 * right.m22;
        float nm22 = m02 * right.m20 + m12 * right.m21 + m22 * right.m22;
        m00 = nm00; m01 = nm01; m02 = nm02;
        m10 = nm10; m11 = nm11; m12 = nm12;
        m20 = nm20; m21 = nm21; m22 = nm22;
        return this;
    }

    public Vector3f transform(float x, float y, float z, Vector3f dest) {
        dest.x = m00 * x + m10 * y + m20 * z;
        dest.y = m01 * x + m11 * y + m21 * z;
        dest.z = m02 * x + m12 * y + m22 * z;
        return dest;
    }

    public Vector3f transform(Vector3f v) {
        return transform(v.x, v.y, v.z, v);
    }

    public Vector3f transform(Vector3f v, Vector3f dest) {
        return transform(v.x, v.y, v.z, dest);
    }

    public Matrix3f copy() {
        return new Matrix3f(this);
    }

    @Override
    public boolean equals(Object obj) {
        if (this == obj) return true;
        if (!(obj instanceof Matrix3f)) return false;
        Matrix3f o = (Matrix3f) obj;
        return Float.compare(m00, o.m00) == 0 && Float.compare(m01, o.m01) == 0 && Float.compare(m02, o.m02) == 0
                && Float.compare(m10, o.m10) == 0 && Float.compare(m11, o.m11) == 0 && Float.compare(m12, o.m12) == 0
                && Float.compare(m20, o.m20) == 0 && Float.compare(m21, o.m21) == 0 && Float.compare(m22, o.m22) == 0;
    }

    @Override
    public int hashCode() {
        return Arrays.hashCode(get(new float[9]));
    }

    @Override
    public String toString() {
        return "Matrix3f" + Arrays.toString(get(new float[9]));
    }
}
