package immersive_aircraft.backport;

import net.minecraft.block.Block;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.Material;
import net.minecraft.creativetab.CreativeTabs;

/**
 * Common setup for backported full-cube blocks.
 */
public abstract class BlockBackport extends Block {
    protected BlockBackport(String name, Material material, CreativeTabs tab,
                            float hardness, float resistance, SoundType sound,
                            String tool, int harvestLevel) {
        super(material);
        setTranslationKey(BackportMod.MODID + "." + name);
        setCreativeTab(tab);
        setHardness(hardness);
        setResistance(resistance);
        setSoundType(sound);
        if (tool != null) {
            setHarvestLevel(tool, harvestLevel);
        }
    }
}
