package immersive_aircraft.entity.misc;

import com.google.gson.JsonObject;
import immersive_aircraft.util.Utils;
import net.minecraft.network.PacketBuffer;

/**
 * Java 8 port of upstream TrailDescriptor record.
 */
public final class TrailDescriptor {
    public final float x, y, z;
    public final float size;
    public final float rotate;
    public final float gray;
    public final int length;

    public TrailDescriptor(float x, float y, float z, float size, float rotate, float gray, int length) {
        this.x = x; this.y = y; this.z = z;
        this.size = size;
        this.rotate = rotate;
        this.gray = gray;
        this.length = length;
    }

    public float x() { return x; }
    public float y() { return y; }
    public float z() { return z; }
    public float size() { return size; }
    public float rotate() { return rotate; }
    public float gray() { return gray; }
    public int length() { return length; }

    public static TrailDescriptor fromJson(JsonObject json) {
        float x = Utils.getFloatElement(json, "x");
        float y = Utils.getFloatElement(json, "y");
        float z = Utils.getFloatElement(json, "z");
        float size = Utils.getFloatElement(json, "size");
        float rotate = Utils.getFloatElement(json, "rotate");
        float gray = Utils.getFloatElement(json, "gray");
        int length = Utils.getIntElement(json, "length");
        return new TrailDescriptor(x, y, z, size, rotate, gray, length);
    }

    public static TrailDescriptor decode(PacketBuffer buf) {
        float x = buf.readFloat();
        float y = buf.readFloat();
        float z = buf.readFloat();
        float size = buf.readFloat();
        float rotate = buf.readFloat();
        float gray = buf.readFloat();
        int length = buf.readInt();
        return new TrailDescriptor(x, y, z, size, rotate, gray, length);
    }

    public void encode(PacketBuffer buf) {
        buf.writeFloat(x);
        buf.writeFloat(y);
        buf.writeFloat(z);
        buf.writeFloat(size);
        buf.writeFloat(rotate);
        buf.writeFloat(gray);
        buf.writeInt(length);
    }

    @Override
    public boolean equals(Object obj) {
        if (this == obj) return true;
        if (!(obj instanceof TrailDescriptor)) return false;
        TrailDescriptor o = (TrailDescriptor) obj;
        return Float.compare(x, o.x) == 0 && Float.compare(y, o.y) == 0 && Float.compare(z, o.z) == 0
                && Float.compare(size, o.size) == 0 && Float.compare(rotate, o.rotate) == 0
                && Float.compare(gray, o.gray) == 0 && length == o.length;
    }

    @Override
    public int hashCode() {
        int result = Float.hashCode(x);
        result = 31 * result + Float.hashCode(y);
        result = 31 * result + Float.hashCode(z);
        result = 31 * result + Float.hashCode(size);
        result = 31 * result + Float.hashCode(rotate);
        result = 31 * result + Float.hashCode(gray);
        result = 31 * result + length;
        return result;
    }

    @Override
    public String toString() {
        return "TrailDescriptor[x=" + x + ", y=" + y + ", z=" + z + ", size=" + size
                + ", rotate=" + rotate + ", gray=" + gray + ", length=" + length + "]";
    }
}
