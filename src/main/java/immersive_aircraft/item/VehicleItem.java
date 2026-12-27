package immersive_aircraft.item;

import immersive_aircraft.entity.VehicleEntity;
import net.minecraft.client.util.ITooltipFlag;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.stats.StatList;
import net.minecraft.util.ActionResult;
import net.minecraft.util.EnumActionResult;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.text.Style;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.util.text.TextFormatting;
import net.minecraft.world.World;
import net.minecraftforge.common.util.Constants;

import javax.annotation.Nullable;
import java.util.List;

/** 1.12.2 port of upstream VehicleItem. */
public class VehicleItem extends DescriptionItem {
    public interface VehicleConstructor {
        VehicleEntity create(World world);
    }

    private final VehicleConstructor constructor;
    private final boolean onWater;

    public VehicleItem(VehicleConstructor constructor) {
        this(constructor, true);
    }

    public VehicleItem(VehicleConstructor constructor, boolean onWater) {
        this.constructor = constructor;
        this.onWater = onWater;
    }

    @Override
    public ActionResult<ItemStack> onItemRightClick(World world, EntityPlayer user, EnumHand hand) {
        ItemStack itemStack = user.getHeldItem(hand);
        RayTraceResult hitResult = rayTrace(world, user, onWater);
        if (hitResult == null || hitResult.typeOfHit != RayTraceResult.Type.BLOCK || hitResult.hitVec == null) {
            error(user, "immersive_aircraft.tooltip.no_target");
            return new ActionResult<>(EnumActionResult.PASS, itemStack);
        }

        VehicleEntity entity = constructor.create(world);
        entity.readItemTag(itemStack);

        entity.setPosition(hitResult.hitVec.x, hitResult.hitVec.y, hitResult.hitVec.z);
        entity.rotationYaw = user.rotationYaw;

        if (!world.checkNoEntityCollision(entity.getEntityBoundingBox())
                || !world.getCollisionBoxes(entity, entity.getEntityBoundingBox()).isEmpty()) {
            error(user, "immersive_aircraft.tooltip.no_space");
            return new ActionResult<>(EnumActionResult.FAIL, itemStack);
        }

        if (!world.isRemote) {
            world.spawnEntity(entity);
            if (!user.capabilities.isCreativeMode) {
                itemStack.shrink(1);
                if (itemStack.isEmpty()) {
                    user.setHeldItem(hand, ItemStack.EMPTY);
                }
            }
        }

        user.addStat(StatList.getObjectUseStats(this));
        return new ActionResult<>(EnumActionResult.SUCCESS, itemStack);
    }

    private static void error(EntityPlayer user, String message) {
        user.sendStatusMessage(new TextComponentTranslation(message)
                .setStyle(new Style().setColor(TextFormatting.RED)), true);
    }

    @Override
    public void addInformation(ItemStack stack, @Nullable World world, List<String> tooltips, ITooltipFlag flags) {
        super.addInformation(stack, world, tooltips, flags);

        NBTTagCompound tag = stack.getTagCompound();
        if (tag != null && tag.hasKey("VehicleInventory", Constants.NBT.TAG_LIST)) {
            NBTTagList list = tag.getTagList("VehicleInventory", Constants.NBT.TAG_COMPOUND);
            int count = 0;
            for (int i = 0; i < list.tagCount(); i++) {
                if (!list.getCompoundTagAt(i).isEmpty()) count++;
            }
            tooltips.add(new TextComponentTranslation("immersive_aircraft.tooltip.inventory", count).getFormattedText());
        }
    }
}
