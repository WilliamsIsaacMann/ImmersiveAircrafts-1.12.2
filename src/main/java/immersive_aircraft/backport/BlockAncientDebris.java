package immersive_aircraft.backport;

import net.minecraft.block.SoundType;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.item.Item;

import java.util.Random;

/**
 * Ancient debris: netherite ore backport, drops one netherite scrap when mined
 * with a diamond pickaxe (1.12.2's highest harvest tier). No world generation.
 */
public class BlockAncientDebris extends BlockBackport {
    public BlockAncientDebris() {
        super("ancient_debris", Material.ROCK, CreativeTabs.BUILDING_BLOCKS,
                30.0F, 1200.0F, SoundType.STONE, "pickaxe", 3);
    }

    @Override
    public Item getItemDropped(IBlockState state, Random rand, int fortune) {
        return BackportMod.netheriteScrap;
    }

    @Override
    public int quantityDropped(Random random) {
        return 1;
    }
}
