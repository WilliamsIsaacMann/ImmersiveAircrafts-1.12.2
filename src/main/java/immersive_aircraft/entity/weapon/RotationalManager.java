package immersive_aircraft.entity.weapon;

import immersive_aircraft.Main;
import immersive_aircraft.entity.VehicleEntity;
import immersive_aircraft.util.math.Axis;
import immersive_aircraft.util.math.Matrix3f;
import immersive_aircraft.util.math.Vector3f;
import net.minecraft.entity.Entity;

/**
 * 1.12.2 port of upstream entity/weapon/RotationalManager.java.
 * Uses the pure-Java JOML-equivalent math in immersive_aircraft.util.math.
 */
public class RotationalManager {
    private final Weapon weapon;

    float yaw = 0.0f;
    float pitch = 0.0f;
    float roll = 0.0f;

    float lastYaw = 0.0f;
    float lastPitch = 0.0f;
    float lastRoll = 0.0f;

    public RotationalManager(Weapon weapon) {
        this.weapon = weapon;
    }

    private float turn(float diff) {
        if (diff > Math.PI) {
            diff -= (float) (Math.PI * 2.0f);
        } else if (diff < -Math.PI) {
            diff += (float) (Math.PI * 2.0f);
        }
        return diff;
    }

    public float getPitch(float tickDelta) {
        float diff = turn(pitch - lastPitch);
        return lastPitch + diff * tickDelta;
    }

    public float getYaw(float tickDelta) {
        float diff = turn(yaw - lastYaw);
        return lastYaw + diff * tickDelta;
    }

    public float getRoll(float tickDelta) {
        float diff = turn(roll - lastRoll);
        return lastRoll + diff * tickDelta;
    }

    public void tick() {
        lastYaw = yaw;
        lastPitch = pitch;
        lastRoll = roll;
    }

    public Matrix3f getCamera(VehicleEntity vehicle, Entity operator) {
        Matrix3f camera = new Matrix3f();

        if (VehicleTransforms.adaptPlayerRotation(vehicle) && Main.firstPersonGetter.isFirstPerson()) {
            camera.rotate(Axis.ZP.rotationDegrees(VehicleTransforms.roll(vehicle)));
            camera.rotate(Axis.XP.rotationDegrees(vehicle.rotationPitch));
        }

        camera.rotate(Axis.XP.rotationDegrees(operator.rotationPitch));
        camera.rotate(Axis.YP.rotationDegrees(operator.rotationYaw + 180.0f));

        return camera;
    }

    public void pointTo(VehicleEntity vehicle) {
        pointTo(vehicle, new Vector3f(0.0f, 0.0f, -1.0f));
    }

    public void pointTo(VehicleEntity vehicle, Vector3f normal) {
        screenToGlobal(vehicle, normal);

        // Convert into vehicle space
        Matrix3f vehicleTransform = VehicleTransforms.invertRotation(VehicleTransforms.normalTransform(vehicle));
        normal.mul(vehicleTransform);

        // Convert into weapon space
        Matrix3f weaponTransform = VehicleTransforms.invertRotation(new Matrix3f().set(weapon.getMount().transform()));
        normal.mul(weaponTransform);

        yaw = (float) -Math.atan2(normal.x, normal.z);
        pitch = (float) -Math.atan2(normal.y, Math.sqrt(normal.x * normal.x + normal.z * normal.z));
    }

    public Vector3f screenToGlobal(VehicleEntity vehicle) {
        return screenToGlobal(vehicle, new Vector3f(0.0f, 0.0f, -1.0f));
    }

    public Vector3f screenToGlobal(VehicleEntity vehicle, Vector3f normal) {
        Entity operator = weapon.getOperator();
        if (operator != null) {
            Matrix3f camera = VehicleTransforms.invertRotation(getCamera(vehicle, operator));
            normal.mul(camera);
        }
        return normal;
    }
}
