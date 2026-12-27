package immersive_aircraft.entity;

import immersive_aircraft.client.ColorUtils;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Items;
import net.minecraft.item.ItemDye;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.datasync.DataParameter;
import net.minecraft.network.datasync.DataSerializers;
import net.minecraft.network.datasync.EntityDataManager;
import net.minecraft.util.EnumActionResult;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.World;

import java.awt.Color;

/**
 * Adds dye color support to vehicles, ported from upstream DyeableVehicleEntity
 * (original dye code by Cibernet).
 */
public abstract class DyeableVehicleEntity extends VehicleEntity {
    protected static final DataParameter<Integer> DYE_COLOR = EntityDataManager.createKey(DyeableVehicleEntity.class, DataSerializers.VARINT);

    public DyeableVehicleEntity(World world, boolean canExplodeOnCrash) {
        super(world, canExplodeOnCrash);
    }

    @Override
    protected void entityInit() {
        super.entityInit();
        this.dataManager.register(DYE_COLOR, -1);
    }

    @Override
    public void addItemTag(ItemStack stack) {
        super.addItemTag(stack);

        if (getDyeColor() >= 0) {
            NBTTagCompound tag = stack.getTagCompound();
            if (tag == null) {
                tag = new NBTTagCompound();
                stack.setTagCompound(tag);
            }
            tag.setInteger("Color", getDyeColor());
        }
    }

    @Override
    public void readItemTag(ItemStack stack) {
        super.readItemTag(stack);

        NBTTagCompound tag = stack.getTagCompound();
        if (tag != null && tag.hasKey("Color")) {
            setDyeColor(tag.getInteger("Color"));
        }
    }

    @Override
    protected void readEntityFromNBT(NBTTagCompound tag) {
        super.readEntityFromNBT(tag);
        if (tag.hasKey("Color")) {
            setDyeColor(tag.getInteger("Color"));
        }
    }

    @Override
    protected void writeEntityToNBT(NBTTagCompound tag) {
        super.writeEntityToNBT(tag);
        tag.setInteger("Color", getDyeColor());
    }

    public int getDyeColor() {
        return this.dataManager.get(DYE_COLOR);
    }

    public void setDyeColor(int value) {
        this.dataManager.set(DYE_COLOR, value);
    }

    public int getBodyColor() {
        int[] rgb = ColorUtils.hexToRGB(getDyeColor() < 0 ? getDefaultDyeColor() : getDyeColor());
        float[] hsb = Color.RGBtoHSB(rgb[0], rgb[1], rgb[2], null);

        hsb[2] = MathHelper.clamp(hsb[2], 0.18f, 0.95f);

        Color resultColor = Color.getHSBColor(hsb[0], hsb[1], hsb[2]);
        return resultColor.getRGB();
    }

    public int getHighlightColor() {
        int[] rgb = ColorUtils.hexToRGB(getBodyColor());
        float[] hsb = Color.RGBtoHSB(rgb[0], rgb[1], rgb[2], null);

        hsb[1] = MathHelper.clamp(hsb[1] * 0.88311f, 0, 1);
        hsb[2] = MathHelper.clamp(hsb[2] * 1.11494f, 0, 1);

        Color resultColor = Color.getHSBColor(hsb[0], hsb[1], hsb[2]);
        return resultColor.getRGB();
    }

    public int getDefaultDyeColor() {
        return 0xFFFFFF;
    }

    @Override
    public EnumActionResult interact(EntityPlayer player, EnumHand hand) {
        ItemStack held = player.getHeldItem(hand);
        if (!held.isEmpty() && !player.isSneaking() && getHealth() >= 1.0f) {
            if (held.getItem() instanceof ItemDye) {
                int metadata = held.getItemDamage() & 15;
                int[] colors = ItemDye.DYE_COLORS;
                if (metadata < colors.length) {
                    if (!world.isRemote) {
                        setDyeColor(colors[metadata]);
                        if (!player.capabilities.isCreativeMode) {
                            held.shrink(1);
                            if (held.isEmpty()) {
                                player.setHeldItem(hand, ItemStack.EMPTY);
                            }
                        }
                    }
                    return EnumActionResult.SUCCESS;
                }
            } else if (held.getItem() == Items.WATER_BUCKET && getDyeColor() >= 0) {
                if (!world.isRemote) {
                    setDyeColor(-1);
                    if (!player.capabilities.isCreativeMode) {
                        player.setHeldItem(hand, new ItemStack(Items.BUCKET));
                    }
                }
                return EnumActionResult.SUCCESS;
            }
        }
        return super.interact(player, hand);
    }
}
