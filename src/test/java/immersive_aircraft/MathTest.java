package immersive_aircraft;

import immersive_aircraft.util.Utils;
import immersive_aircraft.util.math.Axis;
import immersive_aircraft.util.math.Matrix3f;
import immersive_aircraft.util.math.Matrix4f;
import immersive_aircraft.util.math.Vector3f;
import immersive_aircraft.util.math.Vector4f;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

public class MathTest {
    private static void assertVec3(float x, float y, float z, Vector3f v) {
        assertEquals(x, v.x(), 1e-5f);
        assertEquals(y, v.y(), 1e-5f);
        assertEquals(z, v.z(), 1e-5f);
    }

    @Test
    public void translationAndTransformPosition() {
        Matrix4f matrix = new Matrix4f().translate(1.0f, 2.0f, 3.0f);
        assertVec3(5.0f, 7.0f, 9.0f, matrix.transformPosition(4.0f, 5.0f, 6.0f, new Vector3f()));

        Vector4f v = matrix.transform(new Vector4f(4.0f, 5.0f, 6.0f, 1.0f));
        assertEquals(5.0f, v.x(), 1e-5f);
        assertEquals(7.0f, v.y(), 1e-5f);
        assertEquals(9.0f, v.z(), 1e-5f);
        assertEquals(1.0f, v.w(), 1e-5f);
    }

    @Test
    public void axisRotationsFollowRightHandConvention() {
        assertVec3(0.0f, 0.0f, 1.0f,
                new Matrix4f().rotate(Axis.XP.rotationDegrees(90.0f)).transformPosition(0.0f, 1.0f, 0.0f, new Vector3f()));
        assertVec3(0.0f, 0.0f, -1.0f,
                new Matrix4f().rotate(Axis.YP.rotationDegrees(90.0f)).transformPosition(1.0f, 0.0f, 0.0f, new Vector3f()));
        assertVec3(0.0f, 1.0f, 0.0f,
                new Matrix4f().rotate(Axis.ZP.rotationDegrees(90.0f)).transformPosition(1.0f, 0.0f, 0.0f, new Vector3f()));
    }

    @Test
    public void translateThenRotateComposesOnTheRight() {
        Matrix4f matrix = new Matrix4f().translate(10.0f, 0.0f, 0.0f).rotate(Axis.ZP.rotationDegrees(90.0f));
        assertVec3(10.0f, 1.0f, 0.0f, matrix.transformPosition(1.0f, 0.0f, 0.0f, new Vector3f()));

        Matrix4f a = new Matrix4f().translate(1.0f, 0.0f, 0.0f);
        Matrix4f b = new Matrix4f().rotate(Axis.ZP.rotationDegrees(90.0f));
        assertVec3(1.0f, 1.0f, 0.0f, a.mul(b).transformPosition(1.0f, 0.0f, 0.0f, new Vector3f()));
    }

    @Test
    public void matrix3RotationAndFromXYZ() {
        assertVec3(0.0f, 1.0f, 0.0f,
                new Matrix3f().rotate(Axis.ZP.rotationDegrees(90.0f)).transform(new Vector3f(1.0f, 0.0f, 0.0f)));

        Matrix4f a = new Matrix4f().rotate(Utils.fromXYZ(0.0f, (float) (Math.PI / 2.0), 0.0f));
        Vector4f v = a.transform(new Vector4f(1.0f, 0.0f, 0.0f, 1.0f));
        assertEquals(0.0f, v.x(), 1e-5f);
        assertEquals(0.0f, v.y(), 1e-5f);
        assertEquals(-1.0f, v.z(), 1e-5f);
        assertEquals(1.0f, v.w(), 1e-5f);
    }

    @Test
    public void vectorOperations() {
        Vector3f v = new Vector3f(3.0f, 4.0f, 0.0f);
        assertEquals(5.0f, v.length(), 1e-5f);
        assertEquals(25.0f, v.dot(v), 1e-5f);
        Vector3f copy = v.copy();
        copy.normalize();
        assertVec3(0.6f, 0.8f, 0.0f, copy);
        assertEquals(3.0f, v.x(), 1e-5f, "copy() must not alias the original");

        assertVec3(2.0f, 3.0f, 4.0f, new Vector3f(1.0f, 1.0f, 1.0f).add(new Vector3f(1.0f, 2.0f, 3.0f)));
        assertVec3(2.0f, 2.0f, 2.0f, new Vector3f(1.0f, 1.0f, 1.0f).mul(2.0f));
        assertVec3(0.0f, 0.0f, 1.0f, new Vector3f(1.0f, 0.0f, 0.0f).cross(new Vector3f(0.0f, 1.0f, 0.0f)));
    }
}
