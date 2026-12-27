package immersive_aircraft.entity.misc;

import com.google.gson.JsonObject;
import immersive_aircraft.util.Utils;
import net.minecraft.network.PacketBuffer;

/**
 * Java 8 port of upstream BoundingBoxDescriptor record.
 */
public final class BoundingBoxDescriptor {
    public final float width;
    public final float height;
    public final float x;
    public final float y;
    public final float z;

    public BoundingBoxDescriptor(float width, float height, float x, float y, float z) {
        this.width = width;
        this.height = height;
        this.x = x;
        this.y = y;
        this.z = z;
    }

    public float width() { return width; }
    public float height() { return height; }
    public float x() { return x; }
    public float y() { return y; }
    public float z() { return z; }

    public static BoundingBoxDescriptor fromJson(JsonObject json) {
        float width = Utils.getFloatElement(json, "width");
        float height = Utils.getFloatElement(json, "height");
        float x = Utils.getFloatElement(json, "x");
        float y = Utils.getFloatElement(json, "y");
        float z = Utils.getFloatElement(json, "z");
        return new BoundingBoxDescriptor(width, height, x, y, z);
    }

    public void encode(PacketBuffer buffer) {
        buffer.writeFloat(width);
        buffer.writeFloat(height);
        buffer.writeFloat(x);
        buffer.writeFloat(y);
        buffer.writeFloat(z);
    }

    public static BoundingBoxDescriptor decode(PacketBuffer buffer) {
        float width = buffer.readFloat();
        float height = buffer.readFloat();
        float x = buffer.readFloat();
        float y = buffer.readFloat();
        float z = buffer.readFloat();
        return new BoundingBoxDescriptor(width, height, x, y, z);
    }

    @Override
    public boolean equals(Object obj) {
        if (this == obj) return true;
        if (!(obj instanceof BoundingBoxDescriptor)) return false;
        BoundingBoxDescriptor o = (BoundingBoxDescriptor) obj;
        return Float.compare(width, o.width) == 0 && Float.compare(height, o.height) == 0
                && Float.compare(x, o.x) == 0 && Float.compare(y, o.y) == 0 && Float.compare(z, o.z) == 0;
    }

    @Override
    public int hashCode() {
        int result = Float.hashCode(width);
        result = 31 * result + Float.hashCode(height);
        result = 31 * result + Float.hashCode(x);
        result = 31 * result + Float.hashCode(y);
        result = 31 * result + Float.hashCode(z);
        return result;
    }

    @Override
    public String toString() {
        return "BoundingBoxDescriptor[width=" + width + ", height=" + height + ", x=" + x + ", y=" + y + ", z=" + z + "]";
    }
}
