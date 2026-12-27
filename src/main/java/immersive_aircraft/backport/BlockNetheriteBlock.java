package immersive_aircraft.backport;

import net.minecraft.block.SoundType;
import net.minecraft.block.material.Material;
import net.minecraft.creativetab.CreativeTabs;

public class BlockNetheriteBlock extends BlockBackport {
    public BlockNetheriteBlock() {
        super("netherite_block", Material.IRON, CreativeTabs.BUILDING_BLOCKS,
                50.0F, 1200.0F, SoundType.METAL, "pickaxe", 3);
    }
}
