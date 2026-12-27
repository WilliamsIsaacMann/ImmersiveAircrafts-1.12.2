package immersive_aircraft.network.c2s;

import immersive_aircraft.cobalt.network.Message;
import immersive_aircraft.entity.InventoryVehicleEntity;
import immersive_aircraft.util.math.Vector3f;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.network.PacketBuffer;

/** 1.12.2 port of upstream network/c2s/FireMessage.java. */
public class FireMessage implements Message {
    private int slot;
    private int index;
    public Vector3f direction;

    public FireMessage() {
        this.direction = new Vector3f();
    }

    public FireMessage(int slot, int index, Vector3f direction) {
        this.slot = slot;
        this.index = index;
        this.direction = direction.copy();
    }

    public int getSlot() {
        return slot;
    }

    public int getIndex() {
        return index;
    }

    @Override
    public void encode(PacketBuffer buf) {
        buf.writeInt(slot);
        buf.writeInt(index);
        buf.writeFloat(direction.x);
        buf.writeFloat(direction.y);
        buf.writeFloat(direction.z);
    }

    @Override
    public void decode(PacketBuffer buf) {
        slot = buf.readInt();
        index = buf.readInt();
        direction = new Vector3f(buf.readFloat(), buf.readFloat(), buf.readFloat());
    }

    @Override
    public void receiveServer(EntityPlayerMP player) {
        if (player.getRidingEntity() instanceof InventoryVehicleEntity) {
            InventoryVehicleEntity vehicle = (InventoryVehicleEntity) player.getRidingEntity();
            if (vehicle.canFireWeapon(player, slot, index)) {
                vehicle.fireWeapon(slot, index, direction);
            }
        }
    }
}
