package immersive_aircraft.entity.inventory.slots;

import com.google.gson.JsonObject;
import immersive_aircraft.entity.InventoryVehicleEntity;
import net.minecraft.inventory.IInventory;
import net.minecraft.inventory.Slot;
import net.minecraft.network.PacketBuffer;

public class UpgradeSlotDescription extends TooltippedSlotDescription {
    public UpgradeSlotDescription(String type, int index, int x, int y, JsonObject json) {
        super(type, index, x, y, json);
    }

    public UpgradeSlotDescription(String type, PacketBuffer buffer) {
        super(type, buffer);
    }

    @Override
    public Slot getSlot(IInventory inventory) {
        return new UpgradeSlot(inventory, index, x, y);
    }

    @Override
    public Slot getSlot(InventoryVehicleEntity vehicle, IInventory inventory) {
        return getSlot(inventory);
    }
}
