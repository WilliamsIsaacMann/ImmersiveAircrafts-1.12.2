package immersive_aircraft.entity.inventory;

import immersive_aircraft.cobalt.network.NetworkHandler;
import immersive_aircraft.entity.InventoryVehicleEntity;
import immersive_aircraft.entity.inventory.slots.SlotDescription;
import immersive_aircraft.network.c2s.InventoryRequest;
import immersive_aircraft.network.s2c.InventoryUpdateMessage;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.inventory.IInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;

import java.util.Arrays;

/**
 * 1.12.2 port of upstream SparseSimpleInventory implementing IInventory.
 * NBT layout is the vanilla 1.12.2 "Items" NBTTagList with "Slot" byte keys.
 * Sync is routed through the static {@link SyncListener} so the networking package
 * can wire InventoryRequest / InventoryUpdateMessage without a circular dependency.
 */
public class SparseSimpleInventory implements IInventory {
    public interface SyncListener {
        void onInventoryRequested(int entityId);

        void onSlotChanged(int entityId, int index, ItemStack stack);
    }

    public static SyncListener SYNC_LISTENER = null;

    private final ItemStack[] stacks;
    private final ItemStack[] tracked;
    private boolean inventoryRequested = false;

    public SparseSimpleInventory(int size) {
        stacks = new ItemStack[size];
        tracked = new ItemStack[size];
        Arrays.fill(stacks, ItemStack.EMPTY);
        Arrays.fill(tracked, ItemStack.EMPTY);
    }

    public void fromTag(NBTTagList tag) {
        Arrays.fill(stacks, ItemStack.EMPTY);
        for (int i = 0; i < tag.tagCount(); i++) {
            NBTTagCompound compound = tag.getCompoundTagAt(i);
            int slot = compound.getByte("Slot") & 255;
            if (slot < getSizeInventory()) {
                stacks[slot] = new ItemStack(compound);
            }
        }
        Arrays.fill(tracked, ItemStack.EMPTY);
        for (int i = 0; i < stacks.length; i++) {
            tracked[i] = stacks[i].copy();
        }
    }

    public NBTTagList createTag() {
        NBTTagList list = new NBTTagList();
        for (int i = 0; i < getSizeInventory(); i++) {
            ItemStack stack = stacks[i];
            if (!stack.isEmpty()) {
                NBTTagCompound compound = new NBTTagCompound();
                compound.setByte("Slot", (byte) i);
                stack.writeToNBT(compound);
                list.appendTag(compound);
            }
        }
        return list;
    }

    public void tick(InventoryVehicleEntity entity) {
        if (entity.world.isRemote) {
            // Sync initial inventory
            if (!inventoryRequested) {
                if (SYNC_LISTENER != null) {
                    SYNC_LISTENER.onInventoryRequested(entity.getEntityId());
                } else {
                    NetworkHandler.sendToServer(new InventoryRequest(entity.getEntityId()));
                }
                inventoryRequested = true;
            }
        } else {
            // Sync changed slots (excluding trailing inventory slots since they won't affect behavior)
            int lastSyncIndex = entity.getInventoryDescription().getLastSyncIndex();
            if (lastSyncIndex == 0) return;
            int index = entity.ticksExisted % lastSyncIndex;
            if (index >= stacks.length) return;
            ItemStack stack = getStackInSlot(index);
            ItemStack trackedStack = tracked[index];
            if (!ItemStack.areItemsEqual(stack, trackedStack) || !ItemStack.areItemStackTagsEqual(stack, trackedStack)) {
                tracked[index] = stack.copy();
                if (SYNC_LISTENER != null) {
                    SYNC_LISTENER.onSlotChanged(entity.getEntityId(), index, stack);
                } else {
                    for (EntityPlayer player : entity.world.playerEntities) {
                        if (!(player instanceof EntityPlayerMP)) continue;
                        if (player.openContainer instanceof immersive_aircraft.screen.VehicleScreenHandler
                                && ((immersive_aircraft.screen.VehicleScreenHandler) player.openContainer).getVehicle() == entity) {
                            continue;
                        }
                        NetworkHandler.sendToPlayer(new InventoryUpdateMessage(entity, index, stack), (EntityPlayerMP) player);
                    }
                }
            }
        }
    }

    @Override
    public int getSizeInventory() {
        return stacks.length;
    }

    @Override
    public boolean isEmpty() {
        for (ItemStack stack : stacks) {
            if (!stack.isEmpty()) return false;
        }
        return true;
    }

    @Override
    public ItemStack getStackInSlot(int index) {
        return index >= 0 && index < stacks.length ? stacks[index] : ItemStack.EMPTY;
    }

    @Override
    public ItemStack decrStackSize(int index, int count) {
        if (index < 0 || index >= stacks.length || stacks[index].isEmpty()) {
            return ItemStack.EMPTY;
        }
        if (stacks[index].getCount() <= count) {
            ItemStack taken = stacks[index];
            stacks[index] = ItemStack.EMPTY;
            markDirty();
            return taken;
        }
        ItemStack taken = stacks[index].splitStack(count);
        if (stacks[index].getCount() == 0) {
            stacks[index] = ItemStack.EMPTY;
        }
        markDirty();
        return taken;
    }

    @Override
    public ItemStack removeStackFromSlot(int index) {
        if (index < 0 || index >= stacks.length) return ItemStack.EMPTY;
        ItemStack stack = stacks[index];
        stacks[index] = ItemStack.EMPTY;
        markDirty();
        return stack;
    }

    @Override
    public void setInventorySlotContents(int index, ItemStack stack) {
        if (index < 0 || index >= stacks.length) return;
        stacks[index] = stack == null ? ItemStack.EMPTY : stack;
        if (!stacks[index].isEmpty() && stacks[index].getCount() > getInventoryStackLimit()) {
            stacks[index].setCount(getInventoryStackLimit());
        }
        markDirty();
    }

    @Override
    public int getInventoryStackLimit() {
        return 64;
    }

    @Override
    public void markDirty() {
    }

    @Override
    public boolean isUsableByPlayer(EntityPlayer player) {
        return true;
    }

    @Override
    public void openInventory(EntityPlayer player) {
    }

    @Override
    public void closeInventory(EntityPlayer player) {
    }

    @Override
    public boolean isItemValidForSlot(int index, ItemStack stack) {
        return true;
    }

    public boolean isItemValidForSlot(SlotDescription description, ItemStack stack) {
        return description.getSlot(this).isItemValid(stack);
    }

    @Override
    public int getField(int id) {
        return 0;
    }

    @Override
    public void setField(int id, int value) {
    }

    @Override
    public int getFieldCount() {
        return 0;
    }

    @Override
    public void clear() {
        Arrays.fill(stacks, ItemStack.EMPTY);
    }

    @Override
    public String getName() {
        return "vehicle";
    }

    @Override
    public boolean hasCustomName() {
        return false;
    }

    @Override
    public net.minecraft.util.text.ITextComponent getDisplayName() {
        return new net.minecraft.util.text.TextComponentString(getName());
    }
}
