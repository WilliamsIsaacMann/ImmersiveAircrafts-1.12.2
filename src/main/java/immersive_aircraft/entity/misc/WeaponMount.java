package immersive_aircraft.entity.misc;

import immersive_aircraft.util.math.Matrix4f;
import net.minecraft.network.PacketBuffer;

/**
 * Java 8 port of upstream WeaponMount record.
 */
public final class WeaponMount {
    public static final WeaponMount EMPTY = new WeaponMount(new Matrix4f(), false);

    public final Matrix4f transform;
    public final boolean blocking;

    public WeaponMount(Matrix4f transform, boolean blocking) {
        this.transform = transform;
        this.blocking = blocking;
    }

    public Matrix4f transform() { return transform; }
    public boolean blocking() { return blocking; }

    public void encode(PacketBuffer buffer) {
        float[] floatValues = new float[16];
        transform.get(floatValues);
        for (int i = 0; i < 16; i++) {
            buffer.writeFloat(floatValues[i]);
        }
        buffer.writeBoolean(blocking);
    }

    public static WeaponMount decode(PacketBuffer buffer) {
        float[] floatValues = new float[16];
        for (int i = 0; i < 16; i++) {
            floatValues[i] = buffer.readFloat();
        }
        Matrix4f matrix = new Matrix4f();
        matrix.set(floatValues);
        return new WeaponMount(matrix, buffer.readBoolean());
    }

    @Override
    public boolean equals(Object obj) {
        if (this == obj) return true;
        if (!(obj instanceof WeaponMount)) return false;
        WeaponMount o = (WeaponMount) obj;
        return blocking == o.blocking && transform.equals(o.transform);
    }

    @Override
    public int hashCode() {
        return 31 * transform.hashCode() + (blocking ? 1 : 0);
    }

    @Override
    public String toString() {
        return "WeaponMount[transform=" + transform + ", blocking=" + blocking + "]";
    }

    public enum Type {
        ROTATING,
        FRONT,
        DROP
    }
}
