package immersive_aircraft.backport;

import net.minecraft.block.Block;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemBlock;
import net.minecraft.item.ItemStack;
import net.minecraft.item.crafting.FurnaceRecipes;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.event.FMLInitializationEvent;
import net.minecraftforge.fml.common.event.FMLPostInitializationEvent;
import net.minecraftforge.fml.common.event.FMLPreInitializationEvent;
import net.minecraftforge.fml.common.registry.ForgeRegistries;
import net.minecraftforge.fml.common.registry.GameRegistry;
import net.minecraftforge.oredict.OreDictionary;

/**
 * Registers the modern vanilla blocks and items backported to 1.12.2 so the
 * converted Immersive Aircraft recipes have their real ingredients.
 *
 * No world generation is registered for any of these blocks.
 */
public final class BackportMod {
    public static final String MODID = "immersive_aircraft";
    public static final int GUI_BLAST_FURNACE = 10;

    public static Block blastFurnace;
    public static Block copperOre;
    public static Block copperBlock;
    public static Block rawCopperBlock;
    public static Block amethystBlock;
    public static Block amethystCluster;
    public static Block buddingAmethyst;
    public static Block ancientDebris;
    public static Block netheriteBlock;

    public static Item rawCopper;
    public static Item copperIngot;
    public static Item copperNugget;
    public static Item amethystShard;
    public static Item netheriteScrap;
    public static Item netheriteIngot;
    public static Item crossbow;
    public static Item spyglass;

    private BackportMod() {}

    public static void preInit(FMLPreInitializationEvent event) {
        blastFurnace = registerBlock("blast_furnace", new BlockBlastFurnace());
        copperOre = registerBlock("copper_ore", new BlockCopperOre());
        copperBlock = registerBlock("copper_block", new BlockCopperBlock());
        rawCopperBlock = registerBlock("raw_copper_block", new BlockRawCopperBlock());
        amethystBlock = registerBlock("amethyst_block", new BlockAmethystBlock());
        amethystCluster = registerBlock("amethyst_cluster", new BlockAmethystCluster());
        buddingAmethyst = registerBlock("budding_amethyst", new BlockBuddingAmethyst());
        ancientDebris = registerBlock("ancient_debris", new BlockAncientDebris());
        netheriteBlock = registerBlock("netherite_block", new BlockNetheriteBlock());

        rawCopper = registerItem("raw_copper", new ItemBackport("raw_copper", CreativeTabs.MISC));
        copperIngot = registerItem("copper_ingot", new ItemBackport("copper_ingot", CreativeTabs.MISC));
        copperNugget = registerItem("copper_nugget", new ItemBackport("copper_nugget", CreativeTabs.MISC));
        amethystShard = registerItem("amethyst_shard", new ItemBackport("amethyst_shard", CreativeTabs.MISC));
        netheriteScrap = registerItem("netherite_scrap", new ItemBackport("netherite_scrap", CreativeTabs.MISC));
        netheriteIngot = registerItem("netherite_ingot", new ItemBackport("netherite_ingot", CreativeTabs.MISC));
        crossbow = registerItem("crossbow", new ItemCrossbow());
        spyglass = registerItem("spyglass", new ItemSpyglass());

        GameRegistry.registerTileEntity(TileEntityBlastFurnace.class, MODID + ":blast_furnace");
        GameRegistry.registerTileEntity(TileEntityBuddingAmethyst.class, MODID + ":budding_amethyst");

        OreDictionary.registerOre("oreCopper", copperOre);
        OreDictionary.registerOre("blockCopper", copperBlock);
        OreDictionary.registerOre("blockRawCopper", rawCopperBlock);
        OreDictionary.registerOre("rawCopper", rawCopper);
        OreDictionary.registerOre("ingotCopper", copperIngot);
        OreDictionary.registerOre("nuggetCopper", copperNugget);
        OreDictionary.registerOre("gemAmethyst", amethystShard);
        OreDictionary.registerOre("blockAmethyst", amethystBlock);
        OreDictionary.registerOre("ancientDebris", ancientDebris);
        OreDictionary.registerOre("scrapNetherite", netheriteScrap);
        OreDictionary.registerOre("ingotNetherite", netheriteIngot);
        OreDictionary.registerOre("blockNetherite", netheriteBlock);

        // BackportEvents references client-only classes (Minecraft, Gui, GL11);
        // registering it on a dedicated server crashes FML preInit.
        if (event.getSide().isClient()) {
            MinecraftForge.EVENT_BUS.register(new BackportEvents());
        }
    }

    public static void init(FMLInitializationEvent event) {
        // Smelting recipes (1.12.2 has no JSON smelting recipe loader).
        FurnaceRecipes.instance().addSmeltingRecipe(
                new ItemStack(rawCopper), new ItemStack(copperIngot), 0.7F);
        FurnaceRecipes.instance().addSmeltingRecipe(
                new ItemStack(copperOre), new ItemStack(copperIngot), 0.7F);
        FurnaceRecipes.instance().addSmeltingRecipe(
                new ItemStack(ancientDebris), new ItemStack(netheriteScrap), 2.0F);
    }

    public static void postInit(FMLPostInitializationEvent event) {
        // Recipes are loaded from assets/immersive_aircraft/recipes/*.json.
    }

    private static Block registerBlock(String name, Block block) {
        block.setRegistryName(name);
        block.setTranslationKey(MODID + "." + name);
        ForgeRegistries.BLOCKS.register(block);
        ItemBlock itemBlock = new ItemBlock(block);
        itemBlock.setRegistryName(name);
        ForgeRegistries.ITEMS.register(itemBlock);
        return block;
    }

    private static Item registerItem(String name, Item item) {
        // ItemBackport sets its own registry name in the constructor; Forge 1.12.2
        // forbids calling setRegistryName twice on the same entry.
        if (item.getRegistryName() == null) {
            item.setRegistryName(name);
        }
        ForgeRegistries.ITEMS.register(item);
        return item;
    }

    public static Object getServerGuiElement(int id, EntityPlayer player, World world, int x, int y, int z) {
        if (id != GUI_BLAST_FURNACE || world == null) return null;
        TileEntity te = world.getTileEntity(new BlockPos(x, y, z));
        if (te instanceof TileEntityBlastFurnace) {
            return new ContainerBlastFurnace(player.inventory, (TileEntityBlastFurnace) te);
        }
        return null;
    }

    public static Object getClientGuiElement(int id, EntityPlayer player, World world, int x, int y, int z) {
        if (id != GUI_BLAST_FURNACE || world == null || !world.isRemote) return null;
        TileEntity te = world.getTileEntity(new BlockPos(x, y, z));
        if (te instanceof TileEntityBlastFurnace) {
            return new GuiBlastFurnace(player.inventory, (TileEntityBlastFurnace) te);
        }
        return null;
    }

    /**
     * Called from the client proxy; blockstate JSON renders the blast furnace,
     * so no tile entity special renderer is required.
     */
    public static void registerClient() {
        BackportEvents.reset();
    }
}
