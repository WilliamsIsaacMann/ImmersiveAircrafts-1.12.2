package immersive_aircraft.cobalt.registration;

import net.minecraft.entity.Entity;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntityFurnace;
import net.minecraftforge.fml.common.registry.GameRegistry;

/**
 * 1.12.2 port of upstream cobalt/registration/CobaltFuelRegistry.java.
 * On 1.12.2 there is no fluid fuel capability API, so fluid fuel lookup uses
 * Config.fluidFuelList keyed by the bucket item's registry name, and the
 * crafting remaining item comes from Item#getContainerItem(ItemStack).
 */
public class CobaltFuelRegistry {
    public static CobaltFuelRegistry INSTANCE = new CobaltFuelRegistry();

    public int get(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return 0;
        }
        int time = GameRegistry.getFuelValue(stack);
        if (time <= 0) {
            time = TileEntityFurnace.getItemBurnTime(stack);
        }
        return time;
    }

    public ItemStack getCraftingRemainingItem(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return ItemStack.EMPTY;
        }
        ItemStack container = stack.getItem().getContainerItem(stack);
        return container == null ? ItemStack.EMPTY : container;
    }

    public int getFluidFuelTime(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return 0;
        }
        String name = stack.getItem().getRegistryName() == null ? "" : stack.getItem().getRegistryName().toString();
        return immersive_aircraft.util.Utils.getFluidFuelTime(name);
    }

    /** Drain exactly one bucket, retaining the updated container in its inventory slot. */
    public int refuelFluid(net.minecraft.inventory.IInventory inventory, int slot) {
        ItemStack stack = inventory.getStackInSlot(slot);
        if (stack == null || stack.isEmpty()) {
            return 0;
        }
        int time = getFluidFuelTime(stack);
        if (time <= 0) {
            return 0;
        }
        ItemStack container = getCraftingRemainingItem(stack);
        stack.shrink(1);
        if (!container.isEmpty()) {
            if (stack.isEmpty()) {
                inventory.setInventorySlotContents(slot, container);
            } else {
                boolean placed = false;
                for (int i = 0; i < inventory.getSizeInventory(); i++) {
                    ItemStack other = inventory.getStackInSlot(i);
                    if (other.isEmpty()) {
                        inventory.setInventorySlotContents(i, container);
                        placed = true;
                        break;
                    }
                }
                if (!placed) {
                    inventory.setInventorySlotContents(slot, container);
                }
            }
        }
        inventory.markDirty();
        return time;
    }

    /** Combined custom config list + vanilla/Forge fuel value + fluid fuel. */
    public static int getFuelTime(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return 0;
        }
        int time = immersive_aircraft.util.Utils.getItemFuelTime(stack);
        if (time <= 0) {
            time = INSTANCE.getFluidFuelTime(stack);
        }
        return time;
    }
}
