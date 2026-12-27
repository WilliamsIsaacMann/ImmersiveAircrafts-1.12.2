package immersive_aircraft.backport;

import net.minecraft.block.Block;
import net.minecraft.block.BlockContainer;
import net.minecraft.block.BlockHorizontal;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.Material;
import net.minecraft.block.properties.PropertyBool;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.inventory.Container;
import net.minecraft.inventory.IInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumBlockRenderType;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraftforge.fml.common.FMLCommonHandler;

import java.util.Random;

/**
 * 1.12.2 backport of the modern Blast Furnace: directional, lit/unlit model
 * states, ore-only 2x speed smelting, and a furnace-style container GUI.
 */
public class BlockBlastFurnace extends BlockContainer {
    public static final PropertyBool LIT = PropertyBool.create("lit");

    public BlockBlastFurnace() {
        super(Material.ROCK);
        setHardness(3.5F);
        setResistance(3.5F);
        setSoundType(SoundType.STONE);
        setCreativeTab(CreativeTabs.BUILDING_BLOCKS);
        setDefaultState(getDefaultState()
                .withProperty(BlockHorizontal.FACING, EnumFacing.NORTH)
                .withProperty(LIT, Boolean.FALSE));
    }

    @Override
    protected BlockStateContainer createBlockState() {
        return new BlockStateContainer(this, BlockHorizontal.FACING, LIT);
    }

    @Override
    public IBlockState getStateFromMeta(int meta) {
        return getDefaultState()
                .withProperty(BlockHorizontal.FACING, EnumFacing.byHorizontalIndex(meta & 3))
                .withProperty(LIT, Boolean.FALSE);
    }

    @Override
    public int getMetaFromState(IBlockState state) {
        return state.getValue(BlockHorizontal.FACING).getHorizontalIndex();
    }

    @Override
    public IBlockState getStateForPlacement(World world, BlockPos pos, EnumFacing facing,
                                            float hitX, float hitY, float hitZ, int meta,
                                            EntityLivingBase placer) {
        return getDefaultState()
                .withProperty(BlockHorizontal.FACING, facing.getOpposite())
                .withProperty(LIT, Boolean.FALSE);
    }

    @Override
    public void onBlockPlacedBy(World world, BlockPos pos, IBlockState state,
                                EntityLivingBase placer, ItemStack stack) {
        EnumFacing facing = placer == null ? EnumFacing.NORTH : placer.getHorizontalFacing().getOpposite();
        world.setBlockState(pos, state.withProperty(BlockHorizontal.FACING, facing), 2);
    }

    @Override
    public TileEntity createNewTileEntity(World worldIn, int meta) {
        return new TileEntityBlastFurnace();
    }

    @Override
    public EnumBlockRenderType getRenderType(IBlockState state) {
        return EnumBlockRenderType.MODEL;
    }

    @Override
    public boolean onBlockActivated(World world, BlockPos pos, IBlockState state,
                                    EntityPlayer player, EnumHand hand, EnumFacing facing,
                                    float hitX, float hitY, float hitZ) {
        if (world.isRemote) return true;
        TileEntity te = world.getTileEntity(pos);
        if (te instanceof TileEntityBlastFurnace) {
            player.openGui(FMLCommonHandler.instance().findContainerFor(BackportMod.MODID),
                    BackportMod.GUI_BLAST_FURNACE, world, pos.getX(), pos.getY(), pos.getZ());
        }
        return true;
    }

    public static void setState(boolean lit, World world, BlockPos pos) {
        IBlockState state = world.getBlockState(pos);
        TileEntity te = world.getTileEntity(pos);
        world.setBlockState(pos, state.withProperty(LIT, Boolean.valueOf(lit)), 3);
        if (te != null) {
            te.validate();
            world.setTileEntity(pos, te);
        }
    }

    @Override
    public void breakBlock(World world, BlockPos pos, IBlockState state) {
        TileEntity te = world.getTileEntity(pos);
        if (te instanceof IInventory) {
            IInventory inv = (IInventory) te;
            for (int i = 0; i < inv.getSizeInventory(); ++i) {
                ItemStack stack = inv.getStackInSlot(i);
                if (!stack.isEmpty()) {
                    Block.spawnAsEntity(world, pos, stack);
                    inv.setInventorySlotContents(i, ItemStack.EMPTY);
                }
            }
        }
        super.breakBlock(world, pos, state);
    }

    @Override
    public void randomDisplayTick(IBlockState state, World world, BlockPos pos, Random rand) {
        if (!state.getValue(LIT)) return;
        EnumFacing facing = state.getValue(BlockHorizontal.FACING);
        double cx = pos.getX() + 0.5D;
        double cy = pos.getY() + 0.0D;
        double cz = pos.getZ() + 0.5D;
        double offset = 0.52D;
        double lateral = rand.nextDouble() * 0.6D - 0.3D;
        EnumFacing left = facing.rotateY();
        double sx = cx + left.getXOffset() * offset + facing.getXOffset() * lateral;
        double sz = cz + left.getZOffset() * offset + facing.getZOffset() * lateral;
        world.spawnParticle(EnumParticleTypes.SMOKE_NORMAL, sx, cy + 0.85D, sz, 0.0D, 0.02D, 0.0D);
        if (rand.nextDouble() < 0.25D) {
            world.spawnParticle(EnumParticleTypes.FLAME, sx, cy + 0.85D, sz, 0.0D, 0.0D, 0.0D);
        }
    }

    @Override
    public boolean hasComparatorInputOverride(IBlockState state) {
        return true;
    }

    @Override
    public int getComparatorInputOverride(IBlockState state, World world, BlockPos pos) {
        TileEntity te = world.getTileEntity(pos);
        return te instanceof IInventory ? Container.calcRedstoneFromInventory((IInventory) te) : 0;
    }
}
