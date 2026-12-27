package immersive_aircraft.network.c2s;

import immersive_aircraft.cobalt.network.Message;
import immersive_aircraft.entity.VehicleEntity;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.network.PacketBuffer;

/** 1.12.2 port of upstream network/c2s/EnginePowerMessage.java. */
public class EnginePowerMessage implements Message {
    private float engineTarget;

    public EnginePowerMessage() {
    }

    public EnginePowerMessage(float engineTarget) {
        this.engineTarget = engineTarget;
    }

    @Override
    public void encode(PacketBuffer buf) {
        buf.writeFloat(engineTarget);
    }

    @Override
    public void decode(PacketBuffer buf) {
        engineTarget = buf.readFloat();
    }

    @Override
    public void receiveServer(EntityPlayerMP player) {
        if (player.getRidingEntity() instanceof VehicleEntity) {
            VehicleEntity vehicle = (VehicleEntity) player.getRidingEntity();
            if (vehicle.getControllingPassenger() == player) {
                immersive_aircraft.network.VehicleControls.setEngineTarget(vehicle, engineTarget);
            }
        }
    }
}
