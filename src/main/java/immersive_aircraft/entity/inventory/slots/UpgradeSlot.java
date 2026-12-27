package immersive_aircraft.entity.inventory.slots;

import net.minecraft.inventory.IInventory;

/** 1.12.2 equivalent of upstream UpgradeSlot. */
public class UpgradeSlot extends TypedSlot {
    public UpgradeSlot(IInventory inventory, int index, int x, int y) {
        super(SlotPredicates::isUpgrade, 1, inventory, index, x, y);
    }
}
