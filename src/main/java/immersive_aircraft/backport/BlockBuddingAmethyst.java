package immersive_aircraft.backport;

import net.minecraft.block.Block;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

import java.util.Random;

/**
 * Budding amethyst: grows amethyst clusters on adjacent air faces over time
 * (no world generation; obtained through crafting).
 */
public class BlockBuddingAmethyst extends BlockBackport {
    public BlockBuddingAmethyst() {
        super("budding_amethyst", Material.GLASS, CreativeTabs.BUILDING_BLOCKS,
                1.5F, 1.5F, SoundType.GLASS, "pickaxe", 0);
        setLightLevel(0.15F);
    }

    @Override
    public boolean hasTileEntity(IBlockState state) {
        return true;
    }

    @Override
    public boolean hasTileEntity() {
        return true;
    }

    @Override
    public TileEntity createTileEntity(World world, IBlockState state) {
        return new TileEntityBuddingAmethyst();
    }

    @Override
    public Item getItemDropped(IBlockState state, Random rand, int fortune) {
        return Items.AIR;
    }
}
