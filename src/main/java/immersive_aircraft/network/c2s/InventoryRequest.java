package immersive_aircraft.network.c2s;

import immersive_aircraft.cobalt.network.Message;
import immersive_aircraft.cobalt.network.NetworkHandler;
import immersive_aircraft.entity.InventoryVehicleEntity;
import immersive_aircraft.network.s2c.InventoryUpdateMessage;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.ItemStack;
import net.minecraft.network.PacketBuffer;

/** 1.12.2 port of upstream network/c2s/InventoryRequest.java. */
public class InventoryRequest implements Message {
    private int vehicleId;

    public InventoryRequest() {
    }

    public InventoryRequest(int id) {
        this.vehicleId = id;
    }

    @Override
    public void encode(PacketBuffer buf) {
        buf.writeInt(vehicleId);
    }

    @Override
    public void decode(PacketBuffer buf) {
        vehicleId = buf.readInt();
    }

    @Override
    public void receiveServer(EntityPlayerMP player) {
        Entity entity = player.world.getEntityByID(vehicleId);
        if (entity instanceof InventoryVehicleEntity) {
            InventoryVehicleEntity vehicle = (InventoryVehicleEntity) entity;
            int size = vehicle.getInventoryDescription().getInventorySize();
            for (int i = 0; i < size; i++) {
                ItemStack stack = vehicle.getInventory().getStackInSlot(i);
                if (stack == null || stack.isEmpty()) {
                    continue;
                }
                NetworkHandler.sendToPlayer(new InventoryUpdateMessage(entity, i, stack), player);
            }
        }
    }
}
