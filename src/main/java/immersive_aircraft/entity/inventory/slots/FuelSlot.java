package immersive_aircraft.entity.inventory.slots;

import immersive_aircraft.util.Utils;
import net.minecraft.inventory.IInventory;
import net.minecraft.item.ItemStack;

/** 1.12.2 equivalent of upstream FuelSlot. */
public class FuelSlot extends TypedSlot {
    public FuelSlot(IInventory inventory, int index, int x, int y) {
        super(stack -> Utils.getFuelTime(stack) > 0, 64, inventory, index, x, y);
    }
}
