package immersive_aircraft.backport;

import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ActionResult;
import net.minecraft.util.EnumActionResult;
import net.minecraft.util.EnumHand;
import net.minecraft.world.World;

/**
 * 1.12.2 backport of the modern Spyglass: right-click toggles the zoomed view
 * (FOV x0.25 + scope vignette); crouching or right-clicking again toggles off.
 */
public class ItemSpyglass extends Item {
    public ItemSpyglass() {
        setMaxStackSize(1);
        setCreativeTab(CreativeTabs.TOOLS);
        setTranslationKey(BackportMod.MODID + ".spyglass");
    }

    @Override
    public ActionResult<ItemStack> onItemRightClick(World world, EntityPlayer player, EnumHand hand) {
        if (world.isRemote) {
            if (player.isSneaking()) {
                BackportEvents.setScoped(false);
            } else {
                BackportEvents.setScoped(!BackportEvents.isScoped());
            }
        }
        return ActionResult.newResult(EnumActionResult.SUCCESS, player.getHeldItem(hand));
    }
}
