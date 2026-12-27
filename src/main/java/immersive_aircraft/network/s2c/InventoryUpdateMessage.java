package immersive_aircraft.network.s2c;

import immersive_aircraft.cobalt.network.Message;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.inventory.IInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.network.PacketBuffer;

import java.io.IOException;

/**
 * 1.12.2 port of upstream network/s2c/InventoryUpdateMessage.java.
 * Supports both the upstream single-slot form (Entity, index, ItemStack) and
 * the full inventory-list form (int entityId, NBTTagList items) using the
 * vanilla "Items" NBT layout (compounds with "Slot" byte keys).
 */
public class InventoryUpdateMessage implements Message {
    private int vehicle;
    private int index;
    private NBTTagCompound stack;
    private NBTTagList items;

    public InventoryUpdateMessage() {
    }

    public InventoryUpdateMessage(Entity entity, int index, ItemStack stack) {
        this.vehicle = entity.getEntityId();
        this.index = index;
        this.stack = (stack == null || stack.isEmpty()) ? null : stack.writeToNBT(new NBTTagCompound());
        this.items = null;
    }

    public InventoryUpdateMessage(int entityId, NBTTagList items) {
        this.vehicle = entityId;
        this.index = -1;
        this.stack = null;
        this.items = items == null ? new NBTTagList() : items.copy();
    }

    public InventoryUpdateMessage(int entityId, int index, ItemStack stack) {
        this.vehicle = entityId;
        this.index = index;
        this.stack = (stack == null || stack.isEmpty()) ? null : stack.writeToNBT(new NBTTagCompound());
        this.items = null;
    }

    @Override
    public void encode(PacketBuffer buf) {
        buf.writeInt(vehicle);
        buf.writeInt(index);
        if (index < 0) {
            NBTTagCompound wrapper = new NBTTagCompound();
            wrapper.setTag("Items", items == null ? new NBTTagList() : items);
            buf.writeCompoundTag(wrapper);
        } else {
            buf.writeCompoundTag(stack);
        }
    }

    @Override
    public void decode(PacketBuffer buf) {
        vehicle = buf.readInt();
        index = buf.readInt();
        try {
            NBTTagCompound tag = buf.readCompoundTag();
            if (index < 0) {
                items = tag == null ? new NBTTagList() : tag.getTagList("Items", 10);
                stack = null;
            } else {
                stack = tag;
                items = null;
            }
        } catch (IOException e) {
            throw new RuntimeException("[immersive_aircraft] Failed to decode inventory update", e);
        }
    }

    @Override
    public void receiveClient() {
        immersive_aircraft.network.ClientMessageHandler.dispatch(this);
    }

    /** Send the full inventory of an entity to one player. */
    public static void sendFullInventory(Entity entity, NBTTagList items, EntityPlayerMP player) {
        immersive_aircraft.cobalt.network.NetworkHandler.sendToPlayer(new InventoryUpdateMessage(entity.getEntityId(), items), player);
    }

    public int getVehicle() {
        return vehicle;
    }

    public int getIndex() {
        return index;
    }

    public boolean isFullInventory() {
        return index < 0;
    }

    public NBTTagList getItems() {
        return items;
    }

    public ItemStack getStack(Entity entity) {
        return stack == null ? ItemStack.EMPTY : new ItemStack(stack);
    }

    /** Applies the full NBT item list to a client-side IInventory. */
    public void applyFullInventory(IInventory inventory) {
        if (items == null) {
            return;
        }
        for (int i = 0; i < inventory.getSizeInventory(); i++) {
            inventory.setInventorySlotContents(i, ItemStack.EMPTY);
        }
        for (int i = 0; i < items.tagCount(); i++) {
            NBTTagCompound compound = items.getCompoundTagAt(i);
            int slot = compound.getByte("Slot") & 255;
            if (slot >= 0 && slot < inventory.getSizeInventory()) {
                inventory.setInventorySlotContents(slot, new ItemStack(compound));
            }
        }
    }
}
