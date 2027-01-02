package immersive_aircraft.entity;

import immersive_aircraft.ImmersiveAircraftMod;
import immersive_aircraft.WeaponRegistry;
import immersive_aircraft.config.Config;
import immersive_aircraft.entity.inventory.SparseSimpleInventory;
import immersive_aircraft.entity.misc.DamagePerformance;
import immersive_aircraft.entity.inventory.VehicleInventoryDescription;
import immersive_aircraft.entity.inventory.slots.SlotDescription;
import immersive_aircraft.entity.misc.VehicleProperties;
import immersive_aircraft.entity.misc.WeaponMount;
import immersive_aircraft.entity.weapon.Telescope;
import immersive_aircraft.entity.weapon.Weapon;
import immersive_aircraft.item.WeaponItem;
import immersive_aircraft.item.upgrade.VehicleStat;
import immersive_aircraft.item.upgrade.VehicleUpgrade;
import immersive_aircraft.item.upgrade.VehicleUpgradeRegistry;
import immersive_aircraft.screen.VehicleScreenHandler;
import immersive_aircraft.util.math.Vector3f;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.entity.player.InventoryPlayer;
import net.minecraft.init.Items;
import net.minecraft.inventory.Container;
import net.minecraft.inventory.IInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.util.EnumActionResult;
import net.minecraft.util.EnumHand;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.TextComponentString;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.world.IInteractionObject;
import net.minecraft.world.World;
import net.minecraftforge.common.util.Constants;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Vehicle with an inventory, upgrades, weapon mounts, boost rockets and a GUI.
 * Ported from upstream InventoryVehicleEntity to 1.12.2 IInventory / Container APIs.
 */
public abstract class InventoryVehicleEntity extends DyeableVehicleEntity implements IInventory, IInteractionObject {
    private final VehicleProperties properties;
    private SparseSimpleInventory inventory;
    protected final Map<Integer, List<Weapon>> weapons = new HashMap<>();

    public InventoryVehicleEntity(World world, boolean canExplodeOnCrash) {
        super(world, canExplodeOnCrash);

        this.initInventory();
        this.properties = new VehicleProperties(getVehicleData().getProperties(), this);
    }

    public VehicleProperties getProperties() {
        return properties;
    }

    public VehicleInventoryDescription getInventoryDescription() {
        return getVehicleData().getInventoryDescription();
    }

    private static final List<WeaponMount> EMPTY_WEAPONS = Collections.singletonList(WeaponMount.EMPTY);
    private static final Map<WeaponMount.Type, List<WeaponMount>> EMPTY_WEAPONS_MAP = Collections.emptyMap();

    public List<WeaponMount> getWeaponMounts(int slot) {
        ItemStack stack = getInventory().getStackInSlot(slot);
        if (stack.getItem() instanceof WeaponItem) {
            WeaponMount.Type type = ((WeaponItem) stack.getItem()).getMountType();
            return getVehicleData().getWeaponMounts().getOrDefault(slot, EMPTY_WEAPONS_MAP).getOrDefault(type, EMPTY_WEAPONS);
        }
        return EMPTY_WEAPONS;
    }

    public List<ItemStack> getSlots(String slotType) {
        List<SlotDescription> slots = getInventoryDescription().getSlots(slotType);
        List<ItemStack> list = new ArrayList<>(slots.size());
        for (SlotDescription slot : slots) {
            list.add(getInventory().getStackInSlot(slot.index()));
        }
        return list;
    }

    public float getTotalUpgrade(VehicleStat stat) {
        float value = 1.0f;
        List<ItemStack> upgrades = getSlots(VehicleInventoryDescription.UPGRADE);
        for (int step = 0; step < 2; step++) {
            for (ItemStack stack : upgrades) {
                VehicleUpgrade upgrade = VehicleUpgradeRegistry.INSTANCE.getUpgrade(stack.getItem());
                if (upgrade != null) {
                    float u = upgrade.get(stat);

                    if (u > 0 && step == 1)
                        value += u;
                    else if (u < 0 && step == 0)
                        value *= (u + 1);
                }
            }
        }
        return Math.max(0.0f, value);
    }

    protected void initInventory() {
        this.inventory = new SparseSimpleInventory(getInventoryDescription().getInventorySize());
    }

    public SparseSimpleInventory getInventory() {
        int inventorySize = getInventoryDescription().getInventorySize();
        if (inventorySize != inventory.getSizeInventory()) {
            initInventory();
        }
        return inventory;
    }

    @Override
    protected void dropInventory() {
        for (SlotDescription slot : getInventoryDescription().getSlots()) {
            boolean isCargo = VehicleInventoryDescription.INVENTORY.equals(slot.type());
            if ((isCargo && Config.getInstance().dropInventory) || (!isCargo && Config.getInstance().dropUpgrades)) {
                ItemStack stack = getInventory().getStackInSlot(slot.index());
                if (!stack.isEmpty()) {
                    entityDropItem(stack.copy(), 0.0f);
                    getInventory().setInventorySlotContents(slot.index(), ItemStack.EMPTY);
                }
            }
        }
    }

    public Container createMenu(int syncId, InventoryPlayer playerInventory, EntityPlayer player) {
        return new VehicleScreenHandler(syncId, playerInventory, this);
    }

    public void openInventory(EntityPlayerMP player) {
        player.openGui(ImmersiveAircraftMod.instance, ImmersiveAircraftMod.GUI_VEHICLE,
                world, getEntityId(), 0, 0);
    }

    @Override
    public EnumActionResult interact(EntityPlayer player, EnumHand hand) {
        if (getHealth() >= 1.0f) {
            if (!world.isRemote && player.isSneaking() && player.getRidingEntity() != this) {
                Entity primaryPassenger = getPassengerInSeat(0);
                if (primaryPassenger != null) {
                    primaryPassenger.dismountRidingEntity();
                } else if (player instanceof EntityPlayerMP) {
                    openInventory((EntityPlayerMP) player);
                }
                return EnumActionResult.SUCCESS;
            } else if (getPassengerSpace() == 0 && player instanceof EntityPlayerMP) {
                openInventory((EntityPlayerMP) player);
                return EnumActionResult.SUCCESS;
            }
        }
        return super.interact(player, hand);
    }

    @Override
    protected void writeEntityToNBT(NBTTagCompound tag) {
        super.writeEntityToNBT(tag);
        tag.setTag("Inventory", getInventory().createTag());
    }

    @Override
    protected void readEntityFromNBT(NBTTagCompound tag) {
        super.readEntityFromNBT(tag);
        NBTTagList list = tag.getTagList("Inventory", Constants.NBT.TAG_COMPOUND);
        if (list != null) {
            getInventory().fromTag(list);
        }
    }

    @Override
    public void addItemTag(ItemStack stack) {
        super.addItemTag(stack);

        NBTTagCompound tag = stack.getTagCompound();
        if (tag == null) {
            tag = new NBTTagCompound();
            stack.setTagCompound(tag);
        }
        tag.setTag("VehicleInventory", getInventory().createTag());
    }

    @Override
    public void readItemTag(ItemStack stack) {
        super.readItemTag(stack);

        NBTTagCompound tag = stack.getTagCompound();
        if (tag != null && tag.hasKey("VehicleInventory", Constants.NBT.TAG_LIST)) {
            getInventory().fromTag(tag.getTagList("VehicleInventory", Constants.NBT.TAG_COMPOUND));
        }
    }

    @Override
    public void boost() {
        int length = 0;
        for (ItemStack stack : getSlots(VehicleInventoryDescription.BOOSTER)) {
            if (!stack.isEmpty()) {
                NBTTagCompound fireworks = stack.getSubCompound("Fireworks");
                int flight = fireworks != null && fireworks.hasKey("Flight", Constants.NBT.TAG_BYTE)
                        ? fireworks.getByte("Flight") : 1;
                length += Math.max(1, flight);
                stack.shrink(1);
            }
        }
        super.boost(length * 50);
    }

    @Override
    protected void applyBoost() {
        super.applyBoost();

        Vector3f direction = getForwardDirection();
        float thrust = 0.05f * getBoost() / 100.0f * DamagePerformance.boostFactor(getHealth());
        motionX += direction.x * thrust;
        motionY += direction.y * thrust;
        motionZ += direction.z * thrust;
        velocityChanged = true;

        if (ticksExisted % 2 == 0 && world.isRemote) {
            world.spawnParticle(EnumParticleTypes.FIREWORKS_SPARK,
                    posX, posY, posZ,
                    motionX - direction.x, motionY - direction.y, motionZ - direction.z);
        }
    }

    @Override
    public boolean canBoost() {
        for (ItemStack stack : getSlots(VehicleInventoryDescription.BOOSTER)) {
            if (!stack.isEmpty()) return getBoost() <= 0;
        }
        return false;
    }

    @Override
    public void tick() {
        getInventory().tick(this);

        // Check and recreate weapon slots
        int gunnerOffset = 0;
        for (SlotDescription slot : getInventoryDescription().getSlots(VehicleInventoryDescription.WEAPON)) {
            ItemStack weaponItemStack = getInventory().getStackInSlot(slot.index());
            List<Weapon> weapon = weapons.get(slot.index());

            if (weaponItemStack.isEmpty() && weapon != null) {
                weapons.remove(slot.index());
            } else if (!weaponItemStack.isEmpty() && (weapon == null || weapon.isEmpty()
                    || weapon.get(0).getStack() != weaponItemStack)) {
                WeaponRegistry.WeaponConstructor constructor = WeaponRegistry.get(weaponItemStack);
                if (constructor != null) {
                    List<WeaponMount> weaponMounts = getWeaponMounts(slot.index());
                    List<Weapon> mounted = new ArrayList<>(weaponMounts.size());
                    for (WeaponMount weaponMount : weaponMounts) {
                        mounted.add(constructor.create(this, weaponItemStack, weaponMount, slot.index()));
                    }
                    this.weapons.put(slot.index(), mounted);
                }
            }

            List<Weapon> mountedWeapons = weapons.get(slot.index());
            if (mountedWeapons != null) {
                for (Weapon mountedWeapon : mountedWeapons) {
                    mountedWeapon.setGunnerOffset(gunnerOffset);
                }
            }
            gunnerOffset++;
        }

        for (List<Weapon> list : weapons.values()) {
            for (Weapon w : list) {
                w.tick();
            }
        }

        super.tick();
    }

    protected float getGroundDecay() {
        return getProperties().get(VehicleStat.GROUND_FRICTION);
    }

    protected float getWaterDecay() {
        return getProperties().get(VehicleStat.WATER_FRICTION);
    }

    protected float getLavaDecay() {
        return getProperties().get(VehicleStat.LAVA_FRICTION);
    }

    protected void applyFriction() {
        float decay = 1.0f - getProperties().get(VehicleStat.FRICTION);
        double gravity = getGravity();
        if (isInLava()) {
            gravity *= 0.125;
            decay = getLavaDecay();
        } else if (inWater) {
            gravity *= 0.25;
            decay = getWaterDecay();
        } else if (onGround) {
            if (isBeingRidden()) {
                decay = getGroundDecay();
            } else {
                decay = 0.75f;
            }
        }

        Vec3d velocity = new Vec3d(motionX, motionY, motionZ);
        float hd = getProperties().get(VehicleStat.HORIZONTAL_DECAY);
        float vd = getProperties().get(VehicleStat.VERTICAL_DECAY);
        motionX = velocity.x * decay * hd;
        motionY = velocity.y * decay * vd - gravity;
        motionZ = velocity.z * decay * hd;

        float rf = decay * getProperties().get(VehicleStat.ROTATION_DECAY);
        pressingInterpolatedX.decay(0.0f, 1.0f - rf);
        pressingInterpolatedZ.decay(0.0f, 1.0f - rf);
    }

    public Map<Integer, List<Weapon>> getWeapons() {
        return weapons;
    }

    @Override
    public float getDurability() {
        return getProperties().get(VehicleStat.DURABILITY);
    }

    @Override
    public float getFireResistance() {
        return getProperties().getAdditive(VehicleStat.FIRE_RESISTANCE);
    }

    public boolean isScoping() {
        return isScoping(null);
    }

    public boolean isScoping(@Nullable Entity passenger) {
        Collection<List<Weapon>> values = getWeapons().values();
        for (List<Weapon> list : values) {
            for (Weapon weapon : list) {
                if (weapon instanceof Telescope && Boolean.TRUE.equals(((Telescope) weapon).isScoping())
                        && (passenger == null || weapon.getOperator() == passenger)) {
                    return true;
                }
            }
        }
        return false;
    }

    // IInventory proxy methods

    @Override
    public int getSizeInventory() {
        return getInventory().getSizeInventory();
    }

    @Override
    public boolean isEmpty() {
        return getInventory().isEmpty();
    }

    @Override
    public ItemStack getStackInSlot(int index) {
        return getInventory().getStackInSlot(index);
    }

    @Override
    public ItemStack decrStackSize(int index, int count) {
        return getInventory().decrStackSize(index, count);
    }

    @Override
    public ItemStack removeStackFromSlot(int index) {
        return getInventory().removeStackFromSlot(index);
    }

    @Override
    public void setInventorySlotContents(int index, ItemStack stack) {
        getInventory().setInventorySlotContents(index, stack);
    }

    @Override
    public int getInventoryStackLimit() {
        return getInventory().getInventoryStackLimit();
    }

    @Override
    public void markDirty() {
        getInventory().markDirty();
    }

    @Override
    public boolean isUsableByPlayer(EntityPlayer player) {
        return !isDead && getDistance(player) < 8.0F;
    }

    @Override
    public void openInventory(EntityPlayer player) {
        getInventory().openInventory(player);
    }

    @Override
    public void closeInventory(EntityPlayer player) {
        getInventory().closeInventory(player);
    }

    @Override
    public boolean isItemValidForSlot(int index, ItemStack stack) {
        List<SlotDescription> slots = getInventoryDescription().getSlots();
        if (index < 0 || index >= slots.size()) return false;
        return getInventory().isItemValidForSlot(slots.get(index), stack);
    }

    @Override
    public int getField(int id) {
        return getInventory().getField(id);
    }

    @Override
    public void setField(int id, int value) {
        getInventory().setField(id, value);
    }

    @Override
    public int getFieldCount() {
        return getInventory().getFieldCount();
    }

    @Override
    public void clear() {
        getInventory().clear();
    }

    @Override
    public String getName() {
        return "container.immersive_aircraft.vehicle";
    }

    @Override
    public boolean hasCustomName() {
        return super.hasCustomName();
    }

    @Override
    public ITextComponent getDisplayName() {
        // getDisplayName() is drawn as the vehicle inventory GUI title; translate the container
        // key ("Vehicle Inventory") instead of showing the raw "container.immersive_aircraft.vehicle".
        return hasCustomName() ? new TextComponentString(getCustomNameTag())
                : new TextComponentTranslation(getName());
    }

    @Override
    public Container createContainer(InventoryPlayer playerInventory, EntityPlayer player) {
        return new VehicleScreenHandler(player, this);
    }

    @Override
    public String getGuiID() {
        return "immersive_aircraft:vehicle";
    }

    public void clientFireWeapons(Entity entity) {
        for (List<Weapon> list : getWeapons().values()) {
            for (int index = 0; index < list.size(); index++) {
                Weapon weapon = list.get(index);
                if (weapon.getOperator() == entity) {
                    weapon.clientFire(index);
                }
            }
        }
    }

    public boolean canFireWeapon(Entity passenger, int slot, int index) {
        List<Weapon> list = getWeapons().get(slot);
        return isPassenger(passenger) && list != null && index >= 0 && index < list.size()
                && list.get(index).getOperator() == passenger;
    }

    public void fireWeapon(int slot, int index, Vector3f direction) {
        getWeapons().get(slot).get(index).fire(direction);
    }
}
