package immersive_aircraft.backport;

import net.minecraft.block.SoundType;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.BlockFaceShape;
import net.minecraft.block.state.IBlockState;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.item.Item;
import net.minecraft.util.BlockRenderLayer;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;

import java.util.Random;

/**
 * Amethyst cluster: cross-model crystal, drops 2-5 amethyst shards when mined.
 * Grown on budding amethyst faces; no world generation.
 */
public class BlockAmethystCluster extends BlockBackport {
    public BlockAmethystCluster() {
        super("amethyst_cluster", Material.GLASS, CreativeTabs.BUILDING_BLOCKS,
                1.5F, 1.5F, SoundType.GLASS, "pickaxe", 0);
        setLightLevel(0.15F);
    }

    @Override
    public boolean isOpaqueCube(IBlockState state) {
        return false;
    }

    @Override
    public boolean isFullCube(IBlockState state) {
        return false;
    }

    @Override
    public AxisAlignedBB getBoundingBox(IBlockState state, IBlockAccess source, BlockPos pos) {
        return NULL_AABB;
    }

    @Override
    public BlockFaceShape getBlockFaceShape(IBlockAccess worldIn, IBlockState state,
                                            BlockPos pos, net.minecraft.util.EnumFacing face) {
        return BlockFaceShape.UNDEFINED;
    }

    @Override
    public BlockRenderLayer getRenderLayer() {
        return BlockRenderLayer.CUTOUT;
    }

    @Override
    public Item getItemDropped(IBlockState state, Random rand, int fortune) {
        return BackportMod.amethystShard;
    }

    @Override
    public int quantityDropped(Random random) {
        return 2 + random.nextInt(4);
    }

    @Override
    public int quantityDroppedWithBonus(int fortune, Random random) {
        if (fortune > 0) {
            int bonus = random.nextInt(fortune + 2) - 1;
            if (bonus > 0) {
                return Math.min(2 + random.nextInt(fortune + 3) + bonus, 16);
            }
        }
        return quantityDropped(random);
    }
}
