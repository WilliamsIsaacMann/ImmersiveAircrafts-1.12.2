package immersive_aircraft.entity.inventory.slots;

import net.minecraft.inventory.IInventory;
import net.minecraft.item.ItemStack;

import java.util.List;
import java.util.function.Predicate;

/** 1.12.2 equivalent of upstream IngredientSlot, using item IDs / OreDictionary instead of Ingredient codecs. */
public class IngredientSlot extends TypedSlot {
    public IngredientSlot(Predicate<ItemStack> ingredient, int maxStackSize, IInventory inventory, int index, int x, int y) {
        super(ingredient, maxStackSize, inventory, index, x, y);
    }

    public IngredientSlot(List<String> acceptedIds, int maxStackSize, IInventory inventory, int index, int x, int y) {
        super(stack -> {
            if (acceptedIds.isEmpty()) return true;
            for (String id : acceptedIds) {
                if (SlotPredicates.matchesId(stack, id)) return true;
            }
            return false;
        }, maxStackSize, inventory, index, x, y);
    }
}
