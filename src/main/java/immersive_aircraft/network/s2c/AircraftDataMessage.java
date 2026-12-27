package immersive_aircraft.network.s2c;

import immersive_aircraft.cobalt.network.Message;
import immersive_aircraft.data.VehicleDataLoader;
import immersive_aircraft.entity.misc.VehicleData;
import net.minecraft.network.PacketBuffer;
import net.minecraft.util.ResourceLocation;

import java.util.HashMap;
import java.util.Map;

/** 1.12.2 port of upstream network/s2c/AircraftDataMessage.java. */
public class AircraftDataMessage implements Message {
    private static final int MAX_STRING_LENGTH = 32767;

    private final Map<ResourceLocation, VehicleData> data;

    public AircraftDataMessage() {
        this.data = new HashMap<>(VehicleDataLoader.REGISTRY);
    }

    public AircraftDataMessage(Map<ResourceLocation, VehicleData> data) {
        this.data = new HashMap<>(data);
    }

    public AircraftDataMessage(PacketBuffer buf) {
        data = new HashMap<>();
        decode(buf);
    }

    public Map<ResourceLocation, VehicleData> getData() {
        return data;
    }

    @Override
    public void encode(PacketBuffer buf) {
        buf.writeInt(data.size());
        for (Map.Entry<ResourceLocation, VehicleData> entry : data.entrySet()) {
            String id = entry.getKey().toString();
            buf.writeString(id.length() <= MAX_STRING_LENGTH ? id : id.substring(0, MAX_STRING_LENGTH));
            entry.getValue().encode(buf);
        }
    }

    @Override
    public void decode(PacketBuffer buf) {
        data.clear();
        int count = buf.readInt();
        for (int i = 0; i < count; i++) {
            ResourceLocation id = new ResourceLocation(buf.readString(MAX_STRING_LENGTH));
            data.put(id, new VehicleData(buf));
        }
    }

    @Override
    public void receiveClient() {
        VehicleDataLoader.CLIENT_REGISTRY.clear();
        VehicleDataLoader.CLIENT_REGISTRY.putAll(data);
    }
}
