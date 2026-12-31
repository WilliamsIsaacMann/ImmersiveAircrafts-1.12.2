package immersive_aircraft.entity.inventory.slots;

import com.google.gson.JsonObject;
import immersive_aircraft.entity.InventoryVehicleEntity;
import net.minecraft.inventory.IInventory;
import net.minecraft.inventory.Slot;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.network.PacketBuffer;

import java.util.function.Predicate;

public class TypedSlotDescription extends TooltippedSlotDescription {
    final Predicate<ItemStack> predicate;
    final int maxStackSize;

    public TypedSlotDescription(String type, int index, int x, int y, JsonObject json) {
        this(type, index, x, y, json, SlotPredicates.forType(type), maxStackSizeFor(type));
    }

    public TypedSlotDescription(String type, int index, int x, int y, JsonObject json,
                                Class<? extends Item> clazz, int maxStackSize) {
        this(type, index, x, y, json, stack -> stack != null && !stack.isEmpty() && clazz.isInstance(stack.getItem()),
                maxStackSize);
    }

    public TypedSlotDescription(String type, int index, int x, int y, JsonObject json,
                                Predicate<ItemStack> predicate, int maxStackSize) {
        super(type, index, x, y, json);
        this.predicate = predicate;
        this.maxStackSize = maxStackSize;
    }

    public TypedSlotDescription(String type, PacketBuffer buffer) {
        this(type, buffer, SlotPredicates.forType(type));
    }

    public TypedSlotDescription(String type, PacketBuffer buffer, Class<? extends Item> clazz) {
        this(type, buffer, stack -> stack != null && !stack.isEmpty() && clazz.isInstance(stack.getItem()));
    }

    public TypedSlotDescription(String type, PacketBuffer buffer, Predicate<ItemStack> predicate) {
        super(type, buffer);
        this.predicate = predicate;
        this.maxStackSize = buffer.readInt();
    }

    private static int maxStackSizeFor(String type) {
        if ("booster".equals(type) || "torch".equals(type)) return 64;
        return 1;
    }

    @Override
    public Slot getSlot(IInventory inventory) {
        return new TypedSlot(predicate, maxStackSize, inventory, index, x, y);
    }

    @Override
    public Slot getSlot(InventoryVehicleEntity vehicle, IInventory inventory) {
        return getSlot(inventory);
    }

    @Override
    public void encode(PacketBuffer buffer) {
        super.encode(buffer);
        buffer.writeInt(maxStackSize);
    }

    @Override
    public boolean equals(Object obj) {
        if (!super.equals(obj)) return false;
        TypedSlotDescription other = (TypedSlotDescription) obj;
        return maxStackSize == other.maxStackSize;
    }

    @Override
    public int hashCode() {
        return 31 * super.hashCode() + maxStackSize;
    }
}
