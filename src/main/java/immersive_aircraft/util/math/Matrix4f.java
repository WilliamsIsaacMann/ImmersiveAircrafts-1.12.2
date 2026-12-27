package immersive_aircraft.util.math;

import java.util.Arrays;

/**
 * Pure-Java port of the JOML 1.10.5 Matrix4f semantics for Minecraft 1.12.2.
 * Elements are stored column-major: m[row][column] as mRC, with float[]
 * layout [m00, m10, m20, m30, m01, m11, m21, m31, ...].
 * Transform methods compose on the right (this = this * T), matching JOML.
 */
public class Matrix4f {
    public float m00, m01, m02, m03;
    public float m10, m11, m12, m13;
    public float m20, m21, m22, m23;
    public float m30, m31, m32, m33;

    public Matrix4f() {
        identity();
    }

    public Matrix4f(Matrix4f source) {
        set(source);
    }

    public Matrix4f identity() {
        m00 = 1.0f; m01 = 0.0f; m02 = 0.0f; m03 = 0.0f;
        m10 = 0.0f; m11 = 1.0f; m12 = 0.0f; m13 = 0.0f;
        m20 = 0.0f; m21 = 0.0f; m22 = 1.0f; m23 = 0.0f;
        m30 = 0.0f; m31 = 0.0f; m32 = 0.0f; m33 = 1.0f;
        return this;
    }

    public Matrix4f set(Matrix4f source) {
        m00 = source.m00; m01 = source.m01; m02 = source.m02; m03 = source.m03;
        m10 = source.m10; m11 = source.m11; m12 = source.m12; m13 = source.m13;
        m20 = source.m20; m21 = source.m21; m22 = source.m22; m23 = source.m23;
        m30 = source.m30; m31 = source.m31; m32 = source.m32; m33 = source.m33;
        return this;
    }

    public float[] get(float[] dest) {
        dest[0] = m00; dest[1] = m10; dest[2] = m20; dest[3] = m30;
        dest[4] = m01; dest[5] = m11; dest[6] = m21; dest[7] = m31;
        dest[8] = m02; dest[9] = m12; dest[10] = m22; dest[11] = m32;
        dest[12] = m03; dest[13] = m13; dest[14] = m23; dest[15] = m33;
        return dest;
    }

    public Matrix4f set(float[] source) {
        m00 = source[0]; m10 = source[1]; m20 = source[2]; m30 = source[3];
        m01 = source[4]; m11 = source[5]; m21 = source[6]; m31 = source[7];
        m02 = source[8]; m12 = source[9]; m22 = source[10]; m32 = source[11];
        m03 = source[12]; m13 = source[13]; m23 = source[14]; m33 = source[15];
        return this;
    }

    public Matrix4f translate(float x, float y, float z) {
        m30 += m00 * x + m10 * y + m20 * z;
        m31 += m01 * x + m11 * y + m21 * z;
        m32 += m02 * x + m12 * y + m22 * z;
        m33 += m03 * x + m13 * y + m23 * z;
        return this;
    }

    public Matrix4f translate(Vector3f offset) {
        return translate(offset.x, offset.y, offset.z);
    }

    public Matrix4f scale(float x, float y, float z) {
        m00 *= x; m10 *= x; m20 *= x; m30 *= x;
        m01 *= y; m11 *= y; m21 *= y; m31 *= y;
        m02 *= z; m12 *= z; m22 *= z; m32 *= z;
        return this;
    }

    public Matrix4f rotate(Axis.Rotation rotation) {
        return rotate(rotation.quaternion);
    }

    public Matrix4f rotate(Quaternionf q) {
        float x = q.x, y = q.y, z = q.z, w = q.w;
        float x2 = x + x, y2 = y + y, z2 = z + z;
        float xx = x * x2, xy = x * y2, xz = x * z2;
        float yy = y * y2, yz = y * z2, zz = z * z2;
        float wx = w * x2, wy = w * y2, wz = w * z2;
        float m00 = this.m00, m01 = this.m01, m02 = this.m02, m03 = this.m03;
        float m10 = this.m10, m11 = this.m11, m12 = this.m12, m13 = this.m13;
        float m20 = this.m20, m21 = this.m21, m22 = this.m22, m23 = this.m23;
        this.m00 = m00 * (1.0f - (yy + zz)) + m10 * (xy + wz) + m20 * (xz - wy);
        this.m01 = m01 * (1.0f - (yy + zz)) + m11 * (xy + wz) + m21 * (xz - wy);
        this.m02 = m02 * (1.0f - (yy + zz)) + m12 * (xy + wz) + m22 * (xz - wy);
        this.m03 = m03 * (1.0f - (yy + zz)) + m13 * (xy + wz) + m23 * (xz - wy);
        this.m10 = m00 * (xy - wz) + m10 * (1.0f - (xx + zz)) + m20 * (yz + wx);
        this.m11 = m01 * (xy - wz) + m11 * (1.0f - (xx + zz)) + m21 * (yz + wx);
        this.m12 = m02 * (xy - wz) + m12 * (1.0f - (xx + zz)) + m22 * (yz + wx);
        this.m13 = m03 * (xy - wz) + m13 * (1.0f - (xx + zz)) + m23 * (yz + wx);
        this.m20 = m00 * (xz + wy) + m10 * (yz - wx) + m20 * (1.0f - (xx + yy));
        this.m21 = m01 * (xz + wy) + m11 * (yz - wx) + m21 * (1.0f - (xx + yy));
        this.m22 = m02 * (xz + wy) + m12 * (yz - wx) + m22 * (1.0f - (xx + yy));
        this.m23 = m03 * (xz + wy) + m13 * (yz - wx) + m23 * (1.0f - (xx + yy));
        return this;
    }

    /** this = this * right, in JOML column-major convention. */
    public Matrix4f mul(Matrix4f right) {
        float nm00 = m00 * right.m00 + m10 * right.m01 + m20 * right.m02 + m30 * right.m03;
        float nm01 = m01 * right.m00 + m11 * right.m01 + m21 * right.m02 + m31 * right.m03;
        float nm02 = m02 * right.m00 + m12 * right.m01 + m22 * right.m02 + m32 * right.m03;
        float nm03 = m03 * right.m00 + m13 * right.m01 + m23 * right.m02 + m33 * right.m03;
        float nm10 = m00 * right.m10 + m10 * right.m11 + m20 * right.m12 + m30 * right.m13;
        float nm11 = m01 * right.m10 + m11 * right.m11 + m21 * right.m12 + m31 * right.m13;
        float nm12 = m02 * right.m10 + m12 * right.m11 + m22 * right.m12 + m32 * right.m13;
        float nm13 = m03 * right.m10 + m13 * right.m11 + m23 * right.m12 + m33 * right.m13;
        float nm20 = m00 * right.m20 + m10 * right.m21 + m20 * right.m22 + m30 * right.m23;
        float nm21 = m01 * right.m20 + m11 * right.m21 + m21 * right.m22 + m31 * right.m23;
        float nm22 = m02 * right.m20 + m12 * right.m21 + m22 * right.m22 + m32 * right.m23;
        float nm23 = m03 * right.m20 + m13 * right.m21 + m23 * right.m22 + m33 * right.m23;
        float nm30 = m00 * right.m30 + m10 * right.m31 + m20 * right.m32 + m30 * right.m33;
        float nm31 = m01 * right.m30 + m11 * right.m31 + m21 * right.m32 + m31 * right.m33;
        float nm32 = m02 * right.m30 + m12 * right.m31 + m22 * right.m32 + m32 * right.m33;
        float nm33 = m03 * right.m30 + m13 * right.m31 + m23 * right.m32 + m33 * right.m33;
        m00 = nm00; m01 = nm01; m02 = nm02; m03 = nm03;
        m10 = nm10; m11 = nm11; m12 = nm12; m13 = nm13;
        m20 = nm20; m21 = nm21; m22 = nm22; m23 = nm23;
        m30 = nm30; m31 = nm31; m32 = nm32; m33 = nm33;
        return this;
    }

    /** Transforms v by this matrix without perspective divide (JOML Matrix4f.transform(Vector4f)). */
    public Vector4f transform(Vector4f v) {
        float x = v.x, y = v.y, z = v.z, w = v.w;
        v.x = m00 * x + m10 * y + m20 * z + m30 * w;
        v.y = m01 * x + m11 * y + m21 * z + m31 * w;
        v.z = m02 * x + m12 * y + m22 * z + m32 * w;
        v.w = m03 * x + m13 * y + m23 * z + m33 * w;
        return v;
    }

    /** Transforms a position (implicit w = 1), matching JOML transformPosition. */
    public Vector3f transformPosition(float x, float y, float z, Vector3f dest) {
        dest.x = m00 * x + m10 * y + m20 * z + m30;
        dest.y = m01 * x + m11 * y + m21 * z + m31;
        dest.z = m02 * x + m12 * y + m22 * z + m32;
        return dest;
    }

    public Vector3f transformPosition(Vector3f v) {
        return transformPosition(v.x, v.y, v.z, v);
    }

    public Vector3f transformPosition(Vector3f v, Vector3f dest) {
        return transformPosition(v.x, v.y, v.z, dest);
    }

    /** Transforms a direction (implicit w = 0), matching JOML transformDirection. */
    public Vector3f transformDirection(float x, float y, float z, Vector3f dest) {
        dest.x = m00 * x + m10 * y + m20 * z;
        dest.y = m01 * x + m11 * y + m21 * z;
        dest.z = m02 * x + m12 * y + m22 * z;
        return dest;
    }

    public Vector3f transformDirection(Vector3f v) {
        return transformDirection(v.x, v.y, v.z, v);
    }

    public Matrix4f copy() {
        return new Matrix4f(this);
    }

    public Matrix3f normalMatrix() {
        return new Matrix3f().set(this);
    }

    @Override
    public boolean equals(Object obj) {
        if (this == obj) return true;
        if (!(obj instanceof Matrix4f)) return false;
        Matrix4f o = (Matrix4f) obj;
        return Float.compare(m00, o.m00) == 0 && Float.compare(m01, o.m01) == 0
                && Float.compare(m02, o.m02) == 0 && Float.compare(m03, o.m03) == 0
                && Float.compare(m10, o.m10) == 0 && Float.compare(m11, o.m11) == 0
                && Float.compare(m12, o.m12) == 0 && Float.compare(m13, o.m13) == 0
                && Float.compare(m20, o.m20) == 0 && Float.compare(m21, o.m21) == 0
                && Float.compare(m22, o.m22) == 0 && Float.compare(m23, o.m23) == 0
                && Float.compare(m30, o.m30) == 0 && Float.compare(m31, o.m31) == 0
                && Float.compare(m32, o.m32) == 0 && Float.compare(m33, o.m33) == 0;
    }

    @Override
    public int hashCode() {
        float[] values = get(new float[16]);
        return Arrays.hashCode(values);
    }

    @Override
    public String toString() {
        return "Matrix4f" + Arrays.toString(get(new float[16]));
    }
}
