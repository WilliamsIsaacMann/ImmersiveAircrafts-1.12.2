package immersive_aircraft.backport;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Items;
import net.minecraft.inventory.ISidedInventory;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.crafting.FurnaceRecipes;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.tileentity.TileEntityFurnace;
import net.minecraft.tileentity.TileEntityLockable;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.ITickable;
import net.minecraft.util.NonNullList;
import net.minecraft.util.math.MathHelper;
import net.minecraftforge.oredict.OreDictionary;

/**
 * 1.12.2 backport of the modern Blast Furnace tile entity: smelts ores and raw
 * metals at twice the regular furnace speed (100 ticks instead of 200).
 */
public class TileEntityBlastFurnace extends TileEntityLockable implements ITickable, ISidedInventory {
    /** Modern blast furnace cooking time: half of the 200-tick vanilla furnace. */
    public static final int SMELT_TIME = 100;

    private static final int[] SLOTS_TOP = {0};
    private static final int[] SLOTS_BOTTOM = {1};
    private static final int[] SLOTS_SIDES = {0, 1};

    private final NonNullList<ItemStack> inventory = NonNullList.withSize(3, ItemStack.EMPTY);
    private int burnTime;
    private int currentItemBurnTime;
    private int cookTime;
    private String customName;

    @Override
    public int getSizeInventory() {
        return inventory.size();
    }

    @Override
    public boolean isEmpty() {
        for (ItemStack stack : inventory) {
            if (!stack.isEmpty()) return false;
        }
        return true;
    }

    @Override
    public ItemStack getStackInSlot(int index) {
        return inventory.get(index);
    }

    @Override
    public ItemStack decrStackSize(int index, int count) {
        ItemStack stack = inventory.get(index);
        if (stack.isEmpty()) return ItemStack.EMPTY;
        if (stack.getCount() <= count) {
            ItemStack taken = stack;
            inventory.set(index, ItemStack.EMPTY);
            markDirty();
            return taken;
        }
        ItemStack taken = stack.splitStack(count);
        markDirty();
        return taken;
    }

    @Override
    public ItemStack removeStackFromSlot(int index) {
        ItemStack stack = inventory.get(index);
        inventory.set(index, ItemStack.EMPTY);
        return stack;
    }

    @Override
    public void setInventorySlotContents(int index, ItemStack stack) {
        boolean changed = !stack.isEmpty() && !ItemStack.areItemsEqual(stack, inventory.get(index));
        inventory.set(index, stack);
        if (!stack.isEmpty() && stack.getCount() > getInventoryStackLimit()) {
            stack.setCount(getInventoryStackLimit());
        }
        if (changed) markDirty();
    }

    @Override
    public String getName() {
        return hasCustomName() ? customName : "container.immersive_aircraft.blast_furnace";
    }

    @Override
    public boolean hasCustomName() {
        return customName != null && !customName.isEmpty();
    }

    public void setCustomInventoryName(String name) {
        customName = name;
    }

    @Override
    public int getInventoryStackLimit() {
        return 64;
    }

    public boolean isBurning() {
        return burnTime > 0;
    }

    public int getBurnTime() {
        return burnTime;
    }

    public int getCurrentItemBurnTime() {
        return currentItemBurnTime;
    }

    public int getCookTime() {
        return cookTime;
    }

    public int getTotalCookTime() {
        return SMELT_TIME;
    }

    /**
     * Modern blast furnace recipes are restricted to ores, raw metals and
     * ancient debris (the blasting recipe category).
     */
    public static boolean isBlastable(ItemStack stack) {
        if (stack.isEmpty()) return false;
        ItemStack result = FurnaceRecipes.instance().getSmeltingResult(stack);
        if (result.isEmpty()) return false;
        for (int id : OreDictionary.getOreIDs(stack)) {
            String ore = OreDictionary.getOreName(id);
            if (ore.startsWith("ore") || ore.startsWith("raw") || "ancientDebris".equals(ore)) {
                return true;
            }
        }
        Item item = stack.getItem();
        if (item == null || item.getRegistryName() == null) return false;
        String path = item.getRegistryName().getPath();
        return path.endsWith("_ore") || path.startsWith("raw_") || "ancient_debris".equals(path);
    }

    private boolean canSmelt() {
        ItemStack input = inventory.get(0);
        ItemStack output = inventory.get(2);
        if (input.isEmpty() || !isBlastable(input)) return false;
        ItemStack result = FurnaceRecipes.instance().getSmeltingResult(input);
        if (result.isEmpty()) return false;
        if (!output.isEmpty()) {
            if (!output.isItemEqual(result)) return false;
            int newCount = output.getCount() + result.getCount();
            return newCount <= getInventoryStackLimit() && newCount <= output.getMaxStackSize();
        }
        return true;
    }

    public void smeltItem() {
        if (!canSmelt()) return;
        ItemStack result = FurnaceRecipes.instance().getSmeltingResult(inventory.get(0));
        ItemStack output = inventory.get(2);
        if (output.isEmpty()) {
            inventory.set(2, result.copy());
        } else if (output.isItemEqual(result)) {
            output.grow(result.getCount());
        }
        ItemStack input = inventory.get(0);
        if (input.getItem() == Items.LAVA_BUCKET) {
            inventory.set(1, new ItemStack(Items.BUCKET));
        } else {
            input.shrink(1);
        }
        markDirty();
    }

    @Override
    public void update() {
        boolean wasBurning = isBurning();
        boolean dirty = false;

        if (isBurning()) {
            --burnTime;
        }

        if (!world.isRemote) {
            ItemStack fuel = inventory.get(1);
            if (!isBurning() && !fuel.isEmpty() && !inventory.get(0).isEmpty() && canSmelt()) {
                burnTime = TileEntityFurnace.getItemBurnTime(fuel);
                currentItemBurnTime = burnTime;
                if (isBurning()) {
                    dirty = true;
                    Item fuelItem = fuel.getItem();
                    fuel.shrink(1);
                    if (fuel.isEmpty()) {
                        inventory.set(1, fuelItem.getContainerItem(fuel));
                    }
                }
            }

            if (isBurning() && canSmelt()) {
                ++cookTime;
                if (cookTime >= SMELT_TIME) {
                    cookTime = 0;
                    smeltItem();
                    dirty = true;
                }
            } else {
                cookTime = 0;
            }

            if (wasBurning != isBurning()) {
                dirty = true;
                BlockBlastFurnace.setState(isBurning(), world, pos);
            }
        }

        if (dirty) markDirty();
    }

    @Override
    public void readFromNBT(NBTTagCompound compound) {
        super.readFromNBT(compound);
        inventory.clear();
        NBTTagList items = compound.getTagList("Items", 10);
        for (int i = 0; i < items.tagCount(); ++i) {
            NBTTagCompound slot = items.getCompoundTagAt(i);
            int slotIndex = slot.getByte("Slot") & 255;
            if (slotIndex >= 0 && slotIndex < inventory.size()) {
                inventory.set(slotIndex, new ItemStack(slot));
            }
        }
        burnTime = compound.getShort("BurnTime");
        cookTime = compound.getShort("CookTime");
        currentItemBurnTime = TileEntityFurnace.getItemBurnTime(inventory.get(1));
        if (compound.hasKey("CustomName", 8)) {
            customName = compound.getString("CustomName");
        }
    }

    @Override
    public NBTTagCompound writeToNBT(NBTTagCompound compound) {
        super.writeToNBT(compound);
        compound.setShort("BurnTime", (short) burnTime);
        compound.setShort("CookTime", (short) cookTime);
        NBTTagList items = new NBTTagList();
        for (int i = 0; i < inventory.size(); ++i) {
            if (!inventory.get(i).isEmpty()) {
                NBTTagCompound slot = new NBTTagCompound();
                slot.setByte("Slot", (byte) i);
                inventory.get(i).writeToNBT(slot);
                items.appendTag(slot);
            }
        }
        compound.setTag("Items", items);
        if (hasCustomName()) {
            compound.setString("CustomName", customName);
        }
        return compound;
    }

    @Override
    public boolean isUsableByPlayer(EntityPlayer player) {
        if (world.getTileEntity(pos) != this) return false;
        return player.getDistanceSq(pos.getX() + 0.5D, pos.getY() + 0.5D, pos.getZ() + 0.5D) <= 64.0D;
    }

    @Override
    public void openInventory(EntityPlayer player) {}

    @Override
    public void closeInventory(EntityPlayer player) {}

    @Override
    public boolean isItemValidForSlot(int index, ItemStack stack) {
        if (index == 2) return false;
        if (index == 1) return TileEntityFurnace.isItemFuel(stack);
        return isBlastable(stack);
    }

    @Override
    public int[] getSlotsForFace(EnumFacing side) {
        if (side == EnumFacing.UP) return SLOTS_TOP;
        if (side == EnumFacing.DOWN) return SLOTS_BOTTOM;
        return SLOTS_SIDES;
    }

    @Override
    public boolean canInsertItem(int index, ItemStack stack, EnumFacing direction) {
        return isItemValidForSlot(index, stack);
    }

    @Override
    public boolean canExtractItem(int index, ItemStack stack, EnumFacing direction) {
        return index == 2;
    }

    @Override
    public int getField(int id) {
        switch (id) {
            case 0: return burnTime;
            case 1: return currentItemBurnTime;
            case 2: return cookTime;
            case 3: return SMELT_TIME;
            default: return 0;
        }
    }

    @Override
    public void setField(int id, int value) {
        switch (id) {
            case 0: burnTime = MathHelper.clamp(value, 0, Short.MAX_VALUE); break;
            case 1: currentItemBurnTime = MathHelper.clamp(value, 0, Short.MAX_VALUE); break;
            case 2: cookTime = MathHelper.clamp(value, 0, SMELT_TIME); break;
            default: break;
        }
    }

    @Override
    public int getFieldCount() {
        return 4;
    }

    @Override
    public void clear() {
        inventory.clear();
    }

    @Override
    public String getGuiID() {
        return BackportMod.MODID + ":blast_furnace";
    }

    @Override
    public net.minecraft.inventory.Container createContainer(net.minecraft.entity.player.InventoryPlayer playerInventory,
                                                             EntityPlayer player) {
        return new ContainerBlastFurnace(playerInventory, this);
    }
}
