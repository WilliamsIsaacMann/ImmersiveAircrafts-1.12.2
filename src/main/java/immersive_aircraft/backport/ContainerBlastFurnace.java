package immersive_aircraft.backport;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.InventoryPlayer;
import net.minecraft.inventory.Container;
import net.minecraft.inventory.IContainerListener;
import net.minecraft.inventory.IInventory;
import net.minecraft.inventory.Slot;
import net.minecraft.inventory.SlotFurnaceFuel;
import net.minecraft.inventory.SlotFurnaceOutput;
import net.minecraft.item.ItemStack;

/**
 * 1.12.2 blast furnace container: 1 ore input, 1 fuel, 1 output plus the
 * player's 3x9 inventory and hotbar, with burn/cook progress synced to clients.
 */
public class ContainerBlastFurnace extends Container {
    private final IInventory tileFurnace;
    private int cookTime;
    private int totalCookTime;
    private int furnaceBurnTime;
    private int currentItemBurnTime;

    public ContainerBlastFurnace(InventoryPlayer playerInventory, IInventory furnaceInventory) {
        tileFurnace = furnaceInventory;

        addSlotToContainer(new Slot(tileFurnace, 0, 56, 17));
        addSlotToContainer(new SlotFurnaceFuel(tileFurnace, 1, 56, 53));
        addSlotToContainer(new SlotFurnaceOutput(playerInventory.player, tileFurnace, 2, 116, 35));

        for (int row = 0; row < 3; ++row) {
            for (int col = 0; col < 9; ++col) {
                addSlotToContainer(new Slot(playerInventory, col + row * 9 + 9, 8 + col * 18, 84 + row * 18));
            }
        }
        for (int col = 0; col < 9; ++col) {
            addSlotToContainer(new Slot(playerInventory, col, 8 + col * 18, 142));
        }
    }

    @Override
    public void addListener(IContainerListener listener) {
        super.addListener(listener);
        listener.sendAllWindowProperties(this, tileFurnace);
    }

    @Override
    public void detectAndSendChanges() {
        super.detectAndSendChanges();
        for (int i = 0; i < listeners.size(); ++i) {
            IContainerListener listener = listeners.get(i);
            if (cookTime != tileFurnace.getField(2)) {
                listener.sendWindowProperty(this, 2, tileFurnace.getField(2));
            }
            if (furnaceBurnTime != tileFurnace.getField(0)) {
                listener.sendWindowProperty(this, 0, tileFurnace.getField(0));
            }
            if (currentItemBurnTime != tileFurnace.getField(1)) {
                listener.sendWindowProperty(this, 1, tileFurnace.getField(1));
            }
            if (totalCookTime != tileFurnace.getField(3)) {
                listener.sendWindowProperty(this, 3, tileFurnace.getField(3));
            }
        }
        cookTime = tileFurnace.getField(2);
        furnaceBurnTime = tileFurnace.getField(0);
        currentItemBurnTime = tileFurnace.getField(1);
        totalCookTime = tileFurnace.getField(3);
    }

    @Override
    public void updateProgressBar(int id, int data) {
        tileFurnace.setField(id, data);
    }

    @Override
    public boolean canInteractWith(EntityPlayer player) {
        return tileFurnace.isUsableByPlayer(player);
    }

    @Override
    public ItemStack transferStackInSlot(EntityPlayer player, int index) {
        ItemStack stack = ItemStack.EMPTY;
        Slot slot = inventorySlots.get(index);
        if (slot != null && slot.getHasStack()) {
            ItemStack inSlot = slot.getStack();
            stack = inSlot.copy();
            if (index == 2) {
                if (!mergeItemStack(inSlot, 3, 39, true)) return ItemStack.EMPTY;
                slot.onSlotChange(inSlot, stack);
            } else if (index != 1 && index != 0) {
                if (TileEntityBlastFurnace.isBlastable(inSlot)) {
                    if (!mergeItemStack(inSlot, 0, 1, false)) return ItemStack.EMPTY;
                } else if (net.minecraft.tileentity.TileEntityFurnace.isItemFuel(inSlot)) {
                    if (!mergeItemStack(inSlot, 1, 2, false)) return ItemStack.EMPTY;
                } else if (index >= 3 && index < 30) {
                    if (!mergeItemStack(inSlot, 30, 39, false)) return ItemStack.EMPTY;
                } else if (index >= 30 && index < 39) {
                    if (!mergeItemStack(inSlot, 3, 30, false)) return ItemStack.EMPTY;
                }
            } else if (!mergeItemStack(inSlot, 3, 39, false)) {
                return ItemStack.EMPTY;
            }

            if (inSlot.isEmpty()) slot.putStack(ItemStack.EMPTY);
            else slot.onSlotChanged();

            if (inSlot.getCount() == stack.getCount()) return ItemStack.EMPTY;
            slot.onTake(player, inSlot);
        }
        return stack;
    }
}
