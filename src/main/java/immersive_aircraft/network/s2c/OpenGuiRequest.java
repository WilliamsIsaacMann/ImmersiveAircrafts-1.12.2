package immersive_aircraft.network.s2c;

import immersive_aircraft.cobalt.network.Message;
import net.minecraft.network.PacketBuffer;

/** 1.12.2 port of upstream network/s2c/OpenGuiRequest.java. */
public class OpenGuiRequest implements Message {
    private int vehicle;
    private int syncId;

    public OpenGuiRequest() {
    }

    public OpenGuiRequest(int vehicle, int syncId) {
        this.vehicle = vehicle;
        this.syncId = syncId;
    }

    @Override
    public void encode(PacketBuffer buf) {
        buf.writeInt(vehicle);
        buf.writeInt(syncId);
    }

    @Override
    public void decode(PacketBuffer buf) {
        vehicle = buf.readInt();
        syncId = buf.readInt();
    }

    @Override
    public void receiveClient() {
        immersive_aircraft.network.ClientMessageHandler.dispatch(this);
    }

    public int getVehicle() {
        return vehicle;
    }

    public int getSyncId() {
        return syncId;
    }
}
