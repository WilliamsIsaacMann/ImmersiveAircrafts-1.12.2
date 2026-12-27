package immersive_aircraft.network.c2s;

import immersive_aircraft.cobalt.network.Message;
import immersive_aircraft.entity.VehicleEntity;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.network.PacketBuffer;

/** 1.12.2 port of upstream network/c2s/PilotInputMessage.java. */
public class PilotInputMessage implements Message {
    private int vehicleId;
    private float x;
    private float y;
    private float z;

    public PilotInputMessage() {
    }

    public PilotInputMessage(int vehicleId, float x, float y, float z) {
        this.vehicleId = vehicleId;
        this.x = x;
        this.y = y;
        this.z = z;
    }

    @Override
    public void encode(PacketBuffer buf) {
        buf.writeVarInt(vehicleId);
        buf.writeFloat(x);
        buf.writeFloat(y);
        buf.writeFloat(z);
    }

    @Override
    public void decode(PacketBuffer buf) {
        vehicleId = buf.readVarInt();
        x = buf.readFloat();
        y = buf.readFloat();
        z = buf.readFloat();
    }

    @Override
    public void receiveServer(EntityPlayerMP player) {
        if (player.getRidingEntity() instanceof VehicleEntity && ((VehicleEntity) player.getRidingEntity()).getEntityId() == vehicleId) {
            ((VehicleEntity) player.getRidingEntity()).receivePilotInput(player, x, y, z);
        }
    }
}
