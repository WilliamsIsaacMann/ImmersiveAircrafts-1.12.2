package immersive_aircraft.backport;

import net.minecraft.block.SoundType;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;

import java.util.Random;

/**
 * Copper ore: harvestable with a pickaxe, drops 1-3 raw copper (no worldgen).
 */
public class BlockCopperOre extends BlockBackport {
    public BlockCopperOre() {
        super("copper_ore", Material.ROCK, CreativeTabs.BUILDING_BLOCKS,
                3.0F, 3.0F, SoundType.STONE, "pickaxe", 1);
    }

    @Override
    public Item getItemDropped(IBlockState state, Random rand, int fortune) {
        return BackportMod.rawCopper;
    }

    @Override
    public int quantityDropped(Random random) {
        return 1 + random.nextInt(3);
    }

    @Override
    public int quantityDroppedWithBonus(int fortune, Random random) {
        if (fortune > 0) {
            int bonus = random.nextInt(fortune + 2) - 1;
            if (bonus > 0) {
                return Math.min(quantityDropped(random) * (bonus + 1), 8);
            }
        }
        return quantityDropped(random);
    }
}
