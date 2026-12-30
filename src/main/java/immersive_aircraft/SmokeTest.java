package immersive_aircraft;

import immersive_aircraft.backport.BackportMod;
import immersive_aircraft.data.VehicleDataLoader;
import immersive_aircraft.entity.misc.VehicleData;
import immersive_aircraft.entity.BiplaneEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.crafting.CraftingManager;
import net.minecraft.item.crafting.FurnaceRecipes;
import net.minecraft.item.crafting.IRecipe;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.World;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.FMLCommonHandler;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import net.minecraftforge.fml.common.registry.ForgeRegistries;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.lang.ref.WeakReference;

/**
 * Test-only in-game probe (enabled with -Dimmersive_aircraft.smokeTest=true).
 * Verifies that the mod boots in a real dedicated Forge server, the verbatim
 * biplane data/model load, the backported blocks/items and smelting register,
 * and a BiplaneEntity spawns and survives 100 ticks of real server simulation.
 */
public final class SmokeTest {
    private static final Logger LOGGER = LogManager.getLogger();
    private static final int TICKS_TO_OBSERVE = 100;

    private WeakReference<BiplaneEntity> biplane;
    private int ticks;

    private SmokeTest() {
    }

    public static void install() {
        MinecraftForge.EVENT_BUS.register(new SmokeTest());
        LOGGER.info("BIPLANE_SMOKE_TEST: armed");
    }

    @SubscribeEvent
    public void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        MinecraftServer server = FMLCommonHandler.instance().getMinecraftServerInstance();
        if (server == null) {
            return;
        }
        try {
            if (biplane == null) {
                initialize(server);
                return;
            }
            ticks++;
            BiplaneEntity entity = biplane.get();
            if (entity == null || entity.isDead) {
                fail("biplane entity died or was garbage collected at tick " + ticks);
                return;
            }
            if (ticks >= TICKS_TO_OBSERVE) {
                VehicleData data = entity.getVehicleData();
                if (data == null) {
                    fail("biplane has no VehicleData");
                    return;
                }
                if (entity.asItem() != Items.BIPLANE.get()) {
                    fail("biplane asItem mismatch");
                    return;
                }
                // The ASM coremod must have loaded and patched the production (SRG) EntityPlayer:
                // a silently unapplied coremod would bring back the vanilla sneak-dismount.
                if (!immersive_aircraft.core.ImmersiveAircraftTransformer
                        .wasPatched("net.minecraft.entity.player.EntityPlayer")) {
                    fail("coremod transformer did not patch EntityPlayer.updateRidden (patched="
                            + immersive_aircraft.core.ImmersiveAircraftTransformer.patchedClasses() + ")");
                    return;
                }
                LOGGER.info("BIPLANE_SMOKE_TEST: PASS ticks={} pos=({},{},{}) data={} recipes={} blocks={} items={} corepatch={}",
                        ticks, entity.posX, entity.posY, entity.posZ, Entities.BIPLANE,
                        CraftingManager.REGISTRY.getKeys().size(),
                        ForgeRegistries.BLOCKS.getKeys().size(),
                        ForgeRegistries.ITEMS.getKeys().size(),
                        immersive_aircraft.core.ImmersiveAircraftTransformer.patchedClasses());
                server.initiateShutdown();
            }
        } catch (Throwable t) {
            LOGGER.error("BIPLANE_SMOKE_TEST: exception", t);
            fail(t.toString());
        }
    }

    private void initialize(MinecraftServer server) {
        VehicleData data = VehicleDataLoader.get(Entities.BIPLANE);
        if (data == null) {
            fail("VehicleDataLoader.get(biplane) returned null");
            return;
        }
        if (ForgeRegistries.ITEMS.getValue(Main.locate("biplane")) != Items.BIPLANE.get()) {
            fail("biplane item not registered");
            return;
        }
        for (String item : new String[]{"copper_ingot", "raw_copper", "amethyst_shard", "netherite_ingot",
                "crossbow", "spyglass", "blast_furnace"}) {
            if (ForgeRegistries.ITEMS.getValue(Main.locate(item)) == null
                    && ForgeRegistries.BLOCKS.getValue(Main.locate(item)) == null) {
                fail("missing backport " + item);
                return;
            }
        }
        if (FurnaceRecipes.instance().getSmeltingResult(
                new ItemStack(BackportMod.rawCopper)).isEmpty()) {
            fail("raw_copper smelting missing");
            return;
        }
        IRecipe biplaneRecipe = CraftingManager.REGISTRY.getObject(Main.locate("biplane"));
        if (biplaneRecipe == null || biplaneRecipe.getRecipeOutput().getItem() != Items.BIPLANE.get()) {
            fail("biplane crafting recipe not loaded");
            return;
        }
        World world = server.getWorld(0);
        if (world == null) {
            fail("overworld is null");
            return;
        }
        BiplaneEntity vehicle = Entities.create(world);
        vehicle.setPosition(8.5, 80.0, 8.5);
        if (!world.spawnEntity(vehicle)) {
            fail("BiplaneEntity failed to spawn");
            return;
        }
        biplane = new WeakReference<>(vehicle);
        LOGGER.info("BIPLANE_SMOKE_TEST: spawned biplane at (8.5, 80.0, 8.5), observing {} ticks",
                TICKS_TO_OBSERVE);
    }

    private void fail(String reason) {
        LOGGER.error("BIPLANE_SMOKE_TEST: FAIL reason={}", reason);
        MinecraftServer s = FMLCommonHandler.instance().getMinecraftServerInstance();
        if (s != null) {
            s.initiateShutdown();
        }
    }
}
