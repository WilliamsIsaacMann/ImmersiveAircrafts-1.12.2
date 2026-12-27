package immersive_aircraft.entity.inventory.slots;

import com.google.gson.JsonObject;
import immersive_aircraft.entity.InventoryVehicleEntity;
import net.minecraft.inventory.IInventory;
import net.minecraft.inventory.Slot;
import net.minecraft.network.PacketBuffer;

public class FuelSlotDescription extends TooltippedSlotDescription {
    public FuelSlotDescription(String type, int index, int x, int y, JsonObject json) {
        super(type, index, x, y, json);
    }

    public FuelSlotDescription(String type, PacketBuffer buffer) {
        super(type, buffer);
    }

    @Override
    public Slot getSlot(IInventory inventory) {
        return new FuelSlot(inventory, index, x, y);
    }

    @Override
    public Slot getSlot(InventoryVehicleEntity vehicle, IInventory inventory) {
        return getSlot(inventory);
    }
}
