package immersive_aircraft.network.s2c;

import immersive_aircraft.cobalt.network.Message;
import net.minecraft.network.PacketBuffer;

/**
 * Server-to-client packet carrying the position, blast radius and deterministic seed of a
 * Create Big Cannons shell explosion effect. The vanilla explosion still runs server-side
 * (terrain/entity damage and config stay upstream-faithful); this packet only asks clients
 * to render the CBC smoke cloud, fireball and blast sparks.
 */
public class ExplosionEffectMessage implements Message {
    public double x, y, z;
    public float radius;
    public int seed;

    public ExplosionEffectMessage() {
    }

    public ExplosionEffectMessage(double x, double y, double z, float radius, int seed) {
        this.x = x;
        this.y = y;
        this.z = z;
        this.radius = radius;
        this.seed = seed;
    }

    @Override
    public void encode(PacketBuffer buf) {
        buf.writeDouble(x);
        buf.writeDouble(y);
        buf.writeDouble(z);
        buf.writeFloat(radius);
        buf.writeInt(seed);
    }

    @Override
    public void decode(PacketBuffer buf) {
        x = buf.readDouble();
        y = buf.readDouble();
        z = buf.readDouble();
        radius = buf.readFloat();
        seed = buf.readInt();
    }

    @Override
    public void receiveClient() {
        // All client-only references live in ClientMessageHandler (SideTransformer safe).
        immersive_aircraft.network.ClientMessageHandler.dispatch(this);
    }
}
