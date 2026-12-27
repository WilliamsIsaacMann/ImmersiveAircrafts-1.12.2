package immersive_aircraft.network.c2s;

import immersive_aircraft.cobalt.network.Message;
import immersive_aircraft.entity.VehicleEntity;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.network.PacketBuffer;

/** 1.12.2 port of upstream network/c2s/SeatChangeMessage.java. */
public class SeatChangeMessage implements Message {
    private int vehicleId;
    private int seat;

    public SeatChangeMessage() {
    }

    public SeatChangeMessage(int vehicleId, int seat) {
        this.vehicleId = vehicleId;
        this.seat = seat;
    }

    @Override
    public void encode(PacketBuffer buf) {
        buf.writeVarInt(vehicleId);
        buf.writeVarInt(seat);
    }

    @Override
    public void decode(PacketBuffer buf) {
        vehicleId = buf.readVarInt();
        seat = buf.readVarInt();
    }

    @Override
    public void receiveServer(EntityPlayerMP player) {
        if (player.getRidingEntity() instanceof VehicleEntity) {
            VehicleEntity vehicle = (VehicleEntity) player.getRidingEntity();
            if (vehicle.getEntityId() == vehicleId) {
                vehicle.changeSeat(player, seat);
            }
        }
    }
}
