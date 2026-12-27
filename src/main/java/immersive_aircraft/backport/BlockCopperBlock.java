package immersive_aircraft.backport;

import net.minecraft.block.SoundType;
import net.minecraft.block.material.Material;
import net.minecraft.creativetab.CreativeTabs;

public class BlockCopperBlock extends BlockBackport {
    public BlockCopperBlock() {
        super("copper_block", Material.IRON, CreativeTabs.BUILDING_BLOCKS,
                3.0F, 6.0F, SoundType.METAL, "pickaxe", 1);
    }
}
