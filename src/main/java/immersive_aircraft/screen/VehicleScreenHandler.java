package immersive_aircraft.screen;

import immersive_aircraft.entity.InventoryVehicleEntity;
import immersive_aircraft.entity.inventory.slots.SlotDescription;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.InventoryPlayer;
import net.minecraft.inventory.Container;
import net.minecraft.inventory.IInventory;
import net.minecraft.inventory.Slot;
import net.minecraft.item.ItemStack;

/**
 * 1.12.2 port of upstream screen/VehicleScreenHandler.java (AbstractContainerMenu -> Container).
 */
public class VehicleScreenHandler extends Container {
    private final IInventory inventory;
    private final InventoryVehicleEntity vehicle;

    public VehicleScreenHandler(EntityPlayer player, InventoryVehicleEntity vehicle) {
        this(player.inventory, vehicle);
    }

    public VehicleScreenHandler(InventoryPlayer playerInventory, InventoryVehicleEntity vehicle) {
        this.vehicle = vehicle;
        this.inventory = vehicle.getInventory();

        inventory.openInventory(playerInventory.player);

        // Vehicle inventory
        for (SlotDescription slotDescription : this.vehicle.getInventoryDescription().getSlots()) {
            this.addSlotToContainer(slotDescription.getSlot(vehicle, inventory));
        }

        int h = this.vehicle.getInventoryDescription().getHeight() + 20;

        // The player inventory
        for (int y = 0; y < 3; ++y) {
            for (int x = 0; x < 9; ++x) {
                this.addSlotToContainer(new Slot(playerInventory, x + y * 9 + 9, 8 + x * 18, h + y * 18));
            }
        }

        // The player hotbar
        for (int x = 0; x < 9; ++x) {
            this.addSlotToContainer(new Slot(playerInventory, x, 8 + x * 18, h + 58));
        }
    }

    public VehicleScreenHandler(int syncId, InventoryPlayer playerInventory, InventoryVehicleEntity vehicle) {
        this(playerInventory, vehicle);
        this.windowId = syncId;
    }

    @Override
    public boolean canInteractWith(EntityPlayer player) {
        return vehicle.getInventory() == this.inventory
                && this.inventory.isUsableByPlayer(player)
                && vehicle.isEntityAlive()
                && vehicle.getDistance(player) < 8.0F;
    }

    @Override
    public ItemStack transferStackInSlot(EntityPlayer player, int index) {
        ItemStack newStack = ItemStack.EMPTY;
        Slot slot = this.inventorySlots.get(index);
        if (slot != null && slot.getHasStack()) {
            ItemStack originalStack = slot.getStack();
            newStack = originalStack.copy();
            if (index < this.inventory.getSizeInventory()) {
                if (!this.moveItemStackTo(originalStack, this.inventory.getSizeInventory(), this.inventorySlots.size(), true)) {
                    return ItemStack.EMPTY;
                }
            } else if (!this.moveItemStackTo(originalStack, 0, this.inventory.getSizeInventory(), false)) {
                return ItemStack.EMPTY;
            }

            if (originalStack.isEmpty()) {
                slot.putStack(ItemStack.EMPTY);
            } else {
                slot.onSlotChanged();
            }
        }
        return newStack;
    }

    /** Overridden since vanilla mergeItemStack ignores per-slot max stack sizes. */
    @Override
    protected boolean mergeItemStack(ItemStack stack, int startIndex, int endIndex, boolean reverseDirection) {
        return moveItemStackTo(stack, startIndex, endIndex, reverseDirection);
    }

    protected boolean moveItemStackTo(ItemStack stack, int startIndex, int endIndex, boolean unused) {
        boolean inserted = false;

        // Try to stack into matching slots
        if (stack.isStackable()) {
            int i = startIndex;
            while (!stack.isEmpty() && i < endIndex) {
                Slot slot = this.inventorySlots.get(i);
                ItemStack target = slot.getStack();
                if (!target.isEmpty() && areStacksMergeable(stack, target)) {
                    int diff = target.getCount() + stack.getCount();
                    int maxCount = slot.getSlotStackLimit();
                    if (diff <= maxCount) {
                        stack.setCount(0);
                        target.setCount(diff);
                        slot.onSlotChanged();
                        inserted = true;
                    } else if (target.getCount() < maxCount) {
                        stack.shrink(maxCount - target.getCount());
                        target.setCount(maxCount);
                        slot.onSlotChanged();
                        inserted = true;
                    }
                }
                i++;
            }
        }

        // Use empty slots
        if (!stack.isEmpty()) {
            for (int i = startIndex; i < endIndex; i++) {
                Slot slot = this.inventorySlots.get(i);
                ItemStack target = slot.getStack();
                int maxCount = slot.getSlotStackLimit();
                if (target.isEmpty() && slot.isItemValid(stack)) {
                    if (stack.getCount() > maxCount) {
                        slot.putStack(stack.splitStack(maxCount));
                    } else {
                        slot.putStack(stack.splitStack(stack.getCount()));
                    }
                    slot.onSlotChanged();
                    inserted = true;
                    break;
                }
            }
        }
        return inserted;
    }

    private static boolean areStacksMergeable(ItemStack a, ItemStack b) {
        return a.getItem() == b.getItem()
                && (!a.getHasSubtypes() || a.getItemDamage() == b.getItemDamage())
                && ItemStack.areItemStackTagsEqual(a, b);
    }

    @Override
    public void onContainerClosed(EntityPlayer player) {
        super.onContainerClosed(player);
        this.inventory.closeInventory(player);
    }

    public InventoryVehicleEntity getVehicle() {
        return vehicle;
    }
}
