package immersive_aircraft.backport;

import net.minecraft.block.SoundType;
import net.minecraft.block.material.Material;
import net.minecraft.creativetab.CreativeTabs;

public class BlockAmethystBlock extends BlockBackport {
    public BlockAmethystBlock() {
        super("amethyst_block", Material.GLASS, CreativeTabs.BUILDING_BLOCKS,
                1.5F, 1.5F, SoundType.GLASS, "pickaxe", 0);
    }
}
