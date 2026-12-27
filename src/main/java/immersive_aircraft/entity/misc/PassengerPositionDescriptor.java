package immersive_aircraft.entity.misc;

import com.google.gson.JsonObject;
import immersive_aircraft.entity.PassengerPosture;
import immersive_aircraft.util.Utils;
import net.minecraft.network.PacketBuffer;

import java.util.Locale;

/**
 * Java 8 port of upstream PassengerPositionDescriptor record.
 */
public final class PassengerPositionDescriptor {
    public final float x, y, z;
    public final float yaw, pitch, roll;
    public final PassengerPosture posture;
    public final float cameraOffsetX, cameraOffsetY, cameraOffsetZ;

    public PassengerPositionDescriptor(float x, float y, float z,
                                       float yaw, float pitch, float roll,
                                       PassengerPosture posture,
                                       float cameraOffsetX, float cameraOffsetY, float cameraOffsetZ) {
        this.x = x; this.y = y; this.z = z;
        this.yaw = yaw; this.pitch = pitch; this.roll = roll;
        this.posture = posture;
        this.cameraOffsetX = cameraOffsetX; this.cameraOffsetY = cameraOffsetY; this.cameraOffsetZ = cameraOffsetZ;
    }

    public float x() { return x; }
    public float y() { return y; }
    public float z() { return z; }
    public float yaw() { return yaw; }
    public float pitch() { return pitch; }
    public float roll() { return roll; }
    public PassengerPosture posture() { return posture; }
    public float cameraOffsetX() { return cameraOffsetX; }
    public float cameraOffsetY() { return cameraOffsetY; }
    public float cameraOffsetZ() { return cameraOffsetZ; }

    public static PassengerPositionDescriptor fromJson(JsonObject json) {
        float x = Utils.getFloatElement(json, "x");
        float y = Utils.getFloatElement(json, "y");
        float z = Utils.getFloatElement(json, "z");

        float yaw = Utils.getFloatElement(json, "yaw") / 180 * (float) Math.PI;
        float pitch = Utils.getFloatElement(json, "pitch") / 180 * (float) Math.PI;
        float roll = Utils.getFloatElement(json, "roll") / 180 * (float) Math.PI;

        PassengerPosture posture = json.has("posture")
                ? PassengerPosture.valueOf(json.get("posture").getAsString().toUpperCase(Locale.ROOT))
                : PassengerPosture.SEATED;

        float cameraOffsetX = Utils.getFloatElement(json, "cameraOffsetX");
        float cameraOffsetY = Utils.getFloatElement(json, "cameraOffsetY");
        float cameraOffsetZ = Utils.getFloatElement(json, "cameraOffsetZ");

        return new PassengerPositionDescriptor(x, y, z, yaw, pitch, roll, posture,
                cameraOffsetX, cameraOffsetY, cameraOffsetZ);
    }

    public static PassengerPositionDescriptor decode(PacketBuffer buffer) {
        float x = buffer.readFloat();
        float y = buffer.readFloat();
        float z = buffer.readFloat();

        float yaw = buffer.readFloat();
        float pitch = buffer.readFloat();
        float roll = buffer.readFloat();

        PassengerPosture posture = buffer.readEnumValue(PassengerPosture.class);
        float cameraOffsetX = buffer.readFloat();
        float cameraOffsetY = buffer.readFloat();
        float cameraOffsetZ = buffer.readFloat();

        return new PassengerPositionDescriptor(x, y, z, yaw, pitch, roll, posture,
                cameraOffsetX, cameraOffsetY, cameraOffsetZ);
    }

    public void encode(PacketBuffer buffer) {
        buffer.writeFloat(x);
        buffer.writeFloat(y);
        buffer.writeFloat(z);
        buffer.writeFloat(yaw);
        buffer.writeFloat(pitch);
        buffer.writeFloat(roll);
        buffer.writeEnumValue(posture);
        buffer.writeFloat(cameraOffsetX);
        buffer.writeFloat(cameraOffsetY);
        buffer.writeFloat(cameraOffsetZ);
    }

    @Override
    public boolean equals(Object obj) {
        if (this == obj) return true;
        if (!(obj instanceof PassengerPositionDescriptor)) return false;
        PassengerPositionDescriptor o = (PassengerPositionDescriptor) obj;
        return Float.compare(x, o.x) == 0 && Float.compare(y, o.y) == 0 && Float.compare(z, o.z) == 0
                && Float.compare(yaw, o.yaw) == 0 && Float.compare(pitch, o.pitch) == 0 && Float.compare(roll, o.roll) == 0
                && posture == o.posture
                && Float.compare(cameraOffsetX, o.cameraOffsetX) == 0
                && Float.compare(cameraOffsetY, o.cameraOffsetY) == 0
                && Float.compare(cameraOffsetZ, o.cameraOffsetZ) == 0;
    }

    @Override
    public int hashCode() {
        int result = Float.hashCode(x);
        result = 31 * result + Float.hashCode(y);
        result = 31 * result + Float.hashCode(z);
        result = 31 * result + Float.hashCode(yaw);
        result = 31 * result + Float.hashCode(pitch);
        result = 31 * result + Float.hashCode(roll);
        result = 31 * result + (posture == null ? 0 : posture.hashCode());
        result = 31 * result + Float.hashCode(cameraOffsetX);
        result = 31 * result + Float.hashCode(cameraOffsetY);
        result = 31 * result + Float.hashCode(cameraOffsetZ);
        return result;
    }

    @Override
    public String toString() {
        return "PassengerPositionDescriptor[x=" + x + ", y=" + y + ", z=" + z
                + ", yaw=" + yaw + ", pitch=" + pitch + ", roll=" + roll
                + ", posture=" + posture + ", cameraOffset=(" + cameraOffsetX
                + "," + cameraOffsetY + "," + cameraOffsetZ + ")]";
    }
}
