package immersive_aircraft.backport;

import net.minecraft.block.SoundType;
import net.minecraft.block.material.Material;
import net.minecraft.creativetab.CreativeTabs;

public class BlockRawCopperBlock extends BlockBackport {
    public BlockRawCopperBlock() {
        super("raw_copper_block", Material.ROCK, CreativeTabs.BUILDING_BLOCKS,
                3.0F, 3.0F, SoundType.STONE, "pickaxe", 1);
    }
}
