package immersive_aircraft.entity.inventory.slots;

import net.minecraft.inventory.IInventory;
import net.minecraft.inventory.Slot;
import net.minecraft.item.ItemStack;

import java.util.function.Predicate;

/** 1.12.2 equivalent of upstream TypedSlot / FuelSlot / IngredientSlot validation. */
public class TypedSlot extends Slot {
    private final Predicate<ItemStack> predicate;
    private final int slotLimit;

    public TypedSlot(Predicate<ItemStack> predicate, int slotLimit, IInventory inventory, int index, int x, int y) {
        super(inventory, index, x, y);
        this.predicate = predicate;
        this.slotLimit = slotLimit;
    }

    @Override
    public boolean isItemValid(ItemStack stack) {
        return predicate.test(stack);
    }

    @Override
    public int getItemStackLimit(ItemStack stack) {
        return slotLimit;
    }

    @Override
    public int getSlotStackLimit() {
        return slotLimit;
    }
}
