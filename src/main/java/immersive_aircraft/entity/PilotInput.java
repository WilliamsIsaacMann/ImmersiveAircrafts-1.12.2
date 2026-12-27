package immersive_aircraft.entity;

/** Java 8 port of the upstream PilotInput record. */
public final class PilotInput {
    public static final PilotInput NONE = new PilotInput(0.0f, 0.0f, 0.0f);

    public final float x;
    public final float y;
    public final float z;

    public PilotInput(float x, float y, float z) {
        this.x = x;
        this.y = y;
        this.z = z;
    }

    public float x() {
        return x;
    }

    public float y() {
        return y;
    }

    public float z() {
        return z;
    }

    @Override
    public boolean equals(Object obj) {
        if (this == obj) return true;
        if (!(obj instanceof PilotInput)) return false;
        PilotInput other = (PilotInput) obj;
        return Float.compare(x, other.x) == 0
                && Float.compare(y, other.y) == 0
                && Float.compare(z, other.z) == 0;
    }

    @Override
    public int hashCode() {
        int result = Float.hashCode(x);
        result = 31 * result + Float.hashCode(y);
        result = 31 * result + Float.hashCode(z);
        return result;
    }

    @Override
    public String toString() {
        return "PilotInput(" + x + ", " + y + ", " + z + ")";
    }
}
