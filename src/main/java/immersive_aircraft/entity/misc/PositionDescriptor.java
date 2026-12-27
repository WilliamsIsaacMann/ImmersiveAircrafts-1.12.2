package immersive_aircraft.entity.misc;

import com.google.gson.JsonObject;
import immersive_aircraft.util.Utils;
import immersive_aircraft.util.math.Matrix4f;
import net.minecraft.network.PacketBuffer;

/**
 * Java 8 port of upstream PositionDescriptor record, using our pure-Java Matrix4f.
 */
public final class PositionDescriptor {
    public final float x, y, z;
    public final float yaw, pitch, roll;

    public PositionDescriptor(float x, float y, float z, float yaw, float pitch, float roll) {
        this.x = x; this.y = y; this.z = z;
        this.yaw = yaw; this.pitch = pitch; this.roll = roll;
    }

    public float x() { return x; }
    public float y() { return y; }
    public float z() { return z; }
    public float yaw() { return yaw; }
    public float pitch() { return pitch; }
    public float roll() { return roll; }

    public static PositionDescriptor fromJson(JsonObject json) {
        float x = Utils.getFloatElement(json, "x");
        float y = Utils.getFloatElement(json, "y");
        float z = Utils.getFloatElement(json, "z");
        float yaw = Utils.getFloatElement(json, "yaw") / 180 * (float) Math.PI;
        float pitch = Utils.getFloatElement(json, "pitch") / 180 * (float) Math.PI;
        float roll = Utils.getFloatElement(json, "roll") / 180 * (float) Math.PI;
        return new PositionDescriptor(x, y, z, yaw, pitch, roll);
    }

    public static PositionDescriptor decode(PacketBuffer byteBuf) {
        float x = byteBuf.readFloat();
        float y = byteBuf.readFloat();
        float z = byteBuf.readFloat();
        float yaw = byteBuf.readFloat();
        float pitch = byteBuf.readFloat();
        float roll = byteBuf.readFloat();
        return new PositionDescriptor(x, y, z, yaw, pitch, roll);
    }

    public void encode(PacketBuffer buffer) {
        buffer.writeFloat(x);
        buffer.writeFloat(y);
        buffer.writeFloat(z);
        buffer.writeFloat(yaw);
        buffer.writeFloat(pitch);
        buffer.writeFloat(roll);
    }

    public Matrix4f matrix() {
        Matrix4f matrix = new Matrix4f();
        matrix.translate(x, y, z);
        matrix.rotate(Utils.fromXYZ(pitch, yaw, roll));
        return matrix;
    }

    @Override
    public boolean equals(Object obj) {
        if (this == obj) return true;
        if (!(obj instanceof PositionDescriptor)) return false;
        PositionDescriptor o = (PositionDescriptor) obj;
        return Float.compare(x, o.x) == 0 && Float.compare(y, o.y) == 0 && Float.compare(z, o.z) == 0
                && Float.compare(yaw, o.yaw) == 0 && Float.compare(pitch, o.pitch) == 0 && Float.compare(roll, o.roll) == 0;
    }

    @Override
    public int hashCode() {
        int result = Float.hashCode(x);
        result = 31 * result + Float.hashCode(y);
        result = 31 * result + Float.hashCode(z);
        result = 31 * result + Float.hashCode(yaw);
        result = 31 * result + Float.hashCode(pitch);
        result = 31 * result + Float.hashCode(roll);
        return result;
    }

    @Override
    public String toString() {
        return "PositionDescriptor[x=" + x + ", y=" + y + ", z=" + z
                + ", yaw=" + yaw + ", pitch=" + pitch + ", roll=" + roll + "]";
    }
}
