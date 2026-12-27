package immersive_aircraft.backport;

import net.minecraft.block.SoundType;
import net.minecraft.block.material.Material;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.item.Item;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.ITickable;
import net.minecraft.util.math.BlockPos;

import java.util.Random;

/**
 * Grows an amethyst cluster on a random exposed face of the budding amethyst
 * every 60-180 seconds (1200-3600 ticks), mirroring modern bud growth without
 * the intermediate bud block states.
 */
public class TileEntityBuddingAmethyst extends net.minecraft.tileentity.TileEntity implements ITickable {
    private static final Random RANDOM = new Random();
    private int growthTicks = nextDelay();

    private static int nextDelay() {
        return 1200 + RANDOM.nextInt(2400);
    }

    @Override
    public void update() {
        if (world == null || world.isRemote) return;
        if (--growthTicks > 0) return;
        growthTicks = nextDelay();

        EnumFacing[] faces = EnumFacing.values();
        EnumFacing face = faces[RANDOM.nextInt(faces.length)];
        BlockPos target = pos.offset(face);
        if (world.isAirBlock(target) && world.getBlockState(target).getBlock().isReplaceable(world, target)) {
            world.setBlockState(target, BackportMod.amethystCluster.getDefaultState());
            markDirty();
        }
    }
}
