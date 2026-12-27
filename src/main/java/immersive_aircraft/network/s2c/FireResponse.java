package immersive_aircraft.network.s2c;

import immersive_aircraft.cobalt.network.Message;
import immersive_aircraft.util.math.Vector3f;
import immersive_aircraft.util.math.Vector4f;
import net.minecraft.network.PacketBuffer;

/** 1.12.2 port of upstream network/s2c/FireResponse.java. */
public class FireResponse implements Message {
    public double x, y, z;
    public double vx, vy, vz;

    public FireResponse() {
    }

    public FireResponse(double x, double y, double z, double vx, double vy, double vz) {
        this.x = x;
        this.y = y;
        this.z = z;
        this.vx = vx;
        this.vy = vy;
        this.vz = vz;
    }

    public FireResponse(Vector4f position, Vector3f direction) {
        x = position.x;
        y = position.y;
        z = position.z;
        vx = direction.x;
        vy = direction.y;
        vz = direction.z;
    }

    @Override
    public void encode(PacketBuffer buf) {
        buf.writeDouble(x);
        buf.writeDouble(y);
        buf.writeDouble(z);
        buf.writeDouble(vx);
        buf.writeDouble(vy);
        buf.writeDouble(vz);
    }

    @Override
    public void decode(PacketBuffer buf) {
        x = buf.readDouble();
        y = buf.readDouble();
        z = buf.readDouble();
        vx = buf.readDouble();
        vy = buf.readDouble();
        vz = buf.readDouble();
    }

    @Override
    public void receiveClient() {
        immersive_aircraft.network.ClientMessageHandler.dispatch(this);
    }
}
