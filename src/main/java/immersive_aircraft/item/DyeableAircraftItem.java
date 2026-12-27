package immersive_aircraft.item;

import net.minecraft.block.BlockCauldron;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.EnumActionResult;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.fml.common.eventhandler.Event;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

/**
 * 1.12.2 port of upstream DyeableAircraftItem. 1.12.2 has no CauldronInteraction
 * map, so the equivalent water-cauldron dye wash is handled by a Forge event.
 */
public class DyeableAircraftItem extends AircraftItem {
    public static final String COLOR_KEY = "Color";

    public DyeableAircraftItem(AircraftConstructor constructor) {
        super(constructor);
        MinecraftForge.EVENT_BUS.register(new CauldronWashHandler());
    }

    public static int getColor(ItemStack stack) {
        NBTTagCompound tag = stack.getTagCompound();
        return tag != null && tag.hasKey(COLOR_KEY) ? tag.getInteger(COLOR_KEY) : -1;
    }

    public static void setColor(ItemStack stack, int color) {
        NBTTagCompound tag = stack.getTagCompound();
        if (tag == null) {
            tag = new NBTTagCompound();
            stack.setTagCompound(tag);
        }
        tag.setInteger(COLOR_KEY, color);
    }

    public static void removeColor(ItemStack stack) {
        NBTTagCompound tag = stack.getTagCompound();
        if (tag != null) {
            tag.removeTag(COLOR_KEY);
            if (tag.isEmpty()) {
                stack.setTagCompound(null);
            }
        }
    }

    /** Reproduces upstream CauldronInteraction.DYED_ITEM for dyed aircraft items. */
    public static final class CauldronWashHandler {
        @SubscribeEvent
        public void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
            World world = event.getWorld();
            BlockPos pos = event.getPos();
            EnumHand hand = event.getHand();
            ItemStack stack = event.getEntityPlayer().getHeldItem(hand);
            if (stack.isEmpty() || !(stack.getItem() instanceof DyeableAircraftItem) || getColor(stack) < 0) {
                return;
            }
            IBlockState state = world.getBlockState(pos);
            if (state.getBlock() != Blocks.CAULDRON) {
                return;
            }
            int level = state.getValue(BlockCauldron.LEVEL);
            if (level <= 0) {
                return;
            }
            if (!world.isRemote) {
                removeColor(stack);
                ((BlockCauldron) state.getBlock()).setWaterLevel(world, pos, state, level - 1);
                event.getEntityPlayer().addStat(net.minecraft.stats.StatList.ARMOR_CLEANED);
            }
            event.setUseBlock(Event.Result.DENY);
            event.setUseItem(Event.Result.DENY);
            event.setCancellationResult(EnumActionResult.SUCCESS);
        }
    }
}
