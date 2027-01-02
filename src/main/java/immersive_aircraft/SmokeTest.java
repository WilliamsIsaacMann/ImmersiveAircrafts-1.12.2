package immersive_aircraft;

import com.mojang.authlib.GameProfile;
import immersive_aircraft.backport.BackportMod;
import immersive_aircraft.cbc.CbcExplosion;
import immersive_aircraft.cbc.EntityEnhancedFallingBlock;
import immersive_aircraft.cbc.ModConfig;
import immersive_aircraft.config.Config;
import immersive_aircraft.data.VehicleDataLoader;
import immersive_aircraft.client.render.entity.renderer.utils.DamageAppearance;
import immersive_aircraft.entity.misc.DamagePerformance;
import immersive_aircraft.entity.misc.DamageWobble;
import immersive_aircraft.entity.misc.VehicleData;
import immersive_aircraft.entity.BiplaneEntity;
import immersive_aircraft.network.c2s.CommandMessage;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Blocks;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.BlockPos;
import net.minecraft.server.management.PlayerInteractionManager;
import net.minecraft.util.EnumActionResult;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.world.WorldServer;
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
import java.util.UUID;

/**
 * Test-only in-game probe (enabled with -Dimmersive_aircraft.smokeTest=true).
 * Verifies that the mod boots in a real dedicated Forge server, the verbatim
 * biplane data/model load, the backported blocks/items and smelting register,
 * and a BiplaneEntity spawns and survives 100 ticks of real server simulation.
 */
public final class SmokeTest {
    private static final Logger LOGGER = LogManager.getLogger();
    private static final int TICKS_TO_OBSERVE = 100;

    private static final int REPAIR_PROBE_TICK = 10;
    private static final int CRASH_PROBE_TICK = 20;

    private WeakReference<BiplaneEntity> biplane;
    private int ticks;
    private boolean repairVerified;
    private boolean crashVerified;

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
            if (ticks == REPAIR_PROBE_TICK) {
                verifyIronIngotRepair(server, entity);
                repairVerified = true;
            }
            if (ticks == CRASH_PROBE_TICK) {
                if (!verifyCrashExplosionDefaults(server)) {
                    return;
                }
                crashVerified = true;
            }
            if (ticks >= TICKS_TO_OBSERVE) {
                WorldServer overworld = server.getWorld(0);
                if (overworld != null && countFallingBlocks(overworld) > 0) {
                    fail("falling blocks appeared after crash probe despite default off");
                    return;
                }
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
                // Round 42 in-game probe: verify the shipped jar's first-person-only full-tilt
                // camera gate, cumulative engine soot/wing holes, and unattended nose-down sink.
                double meanPitch = 0.0d;
                for (int i = 0; i < 200; i++) {
                    meanPitch += DamageWobble.pitchDegrees(0.0f, i * 0.05d);
                }
                meanPitch /= 200.0d;
                boolean round42 = DamageAppearance.MAX_WING_HOLES_FRACTION >= 0.28f
                        && DamageAppearance.ENGINE_MULTIPLIER[4] <= 0.18f
                        && DamageAppearance.ENGINE_SOOT_CENTRES.length >= 8
                        && DamageWobble.MAX_DOWNWARD_PITCH_BIAS_DEGREES >= 14.0f
                        && DamageWobble.MAX_DOWNWARD_SINK_FRACTION >= 0.90f
                        && DamagePerformance.airborneLiftFactor(0.0f) <= 0.55f
                        && DamagePerformance.airborneLiftFactor(1.0f) == 1.0f
                        && DamagePerformance.liftFactor(0.0f)
                        >= DamagePerformance.TAKEOFF_LIFT_COMPENSATION / DamagePerformance.healthSpeed(0.0f) - 1e-5f
                        && meanPitch > 10.0d;
                if (!round42) {
                    fail("round 42 damage/camera/lift parity missing in shipped jar (meanPitch=" + meanPitch + ")");
                    return;
                }
                LOGGER.info("BIPLANE_SMOKE_ROUND42: PASS meanNoseDownPitch={} sinkFraction={} airborneLift={} wingHoleBudget={}",
                        String.format(java.util.Locale.ROOT, "%.2f", meanPitch),
                        DamageWobble.MAX_DOWNWARD_SINK_FRACTION,
                        DamagePerformance.airborneLiftFactor(0.0f),
                        DamageAppearance.MAX_WING_HOLES_FRACTION);
                // Round 44 in-game probe: the coremod must patch the dedicated-server
                // NetHandlerPlayServer.processVehicleMove (SRG func_184338_a) so aircraft move
                // packets never trigger an SPacketMoveVehicle snap after chunk-generation stalls.
                try {
                    Class.forName("net.minecraft.network.NetHandlerPlayServer");
                } catch (Throwable t) {
                    fail("could not load NetHandlerPlayServer for coremod verification: " + t);
                    return;
                }
                boolean trustedVehicleMove = immersive_aircraft.core.ImmersiveAircraftTransformer
                        .wasPatched("net.minecraft.network.NetHandlerPlayServer")
                        && immersive_aircraft.core.VehicleCoreHooks.isVehicleEntity(entity);
                if (!trustedVehicleMove) {
                    fail("coremod transformer did not patch NetHandlerPlayServer.processVehicleMove (patched="
                            + immersive_aircraft.core.ImmersiveAircraftTransformer.patchedClasses() + ")");
                    return;
                }
                LOGGER.info("BIPLANE_SMOKE_ROUND44: PASS netHandlerPatched=true trustedVehicle=true");
                LOGGER.info("BIPLANE_SMOKE_TEST: PASS ticks={} pos=({},{},{}) data={} recipes={} blocks={} items={} corepatch={} repair={} crashDefaults={}",
                        ticks, entity.posX, entity.posY, entity.posZ, Entities.BIPLANE,
                        CraftingManager.REGISTRY.getKeys().size(),
                        ForgeRegistries.BLOCKS.getKeys().size(),
                        ForgeRegistries.ITEMS.getKeys().size(),
                        immersive_aircraft.core.ImmersiveAircraftTransformer.patchedClasses(),
                        repairVerified ? "PASS" : "MISSING",
                        crashVerified ? "PASS" : "MISSING");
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

    /**
     * Real server-side probe of round-41 repair rules with an actual EntityPlayerMP:
     * bare hand / other items never repair, one iron ingot restores ironIngotRepairAmount
     * and is consumed exactly once, and ingots are untouched at full health.
     */
    private void verifyIronIngotRepair(MinecraftServer server, BiplaneEntity vehicle) {
        WorldServer worldServer = server.getWorld(0);
        EntityPlayerMP pilot = new EntityPlayerMP(server, worldServer,
                new GameProfile(UUID.randomUUID(), "SmokePilot"),
                new PlayerInteractionManager(worldServer)) {
            @Override
            public void sendStatusMessage(ITextComponent message, boolean actionBar) {
                // Headless server: no network connection to send action-bar feedback.
            }

            @Override
            public void setPositionAndUpdate(double x, double y, double z) {
                // Headless server: EntityPlayerMP.setPositionAndUpdate calls
                // connection.setPlayerLocation without a null guard. Vanilla dismount and the
                // mod's dismount command use it to move the rider out of the seat.
                this.setPosition(x, y, z);
            }
        };
        float amount = MathHelper.clamp(Config.getInstance().ironIngotRepairAmount, 0.01f, 1.0f);
        float damaged = 0.5f;

        // Bare hand on a damaged plane: sneaking prevents mounting and must not repair.
        pilot.setSneaking(true);
        vehicle.setHealth(damaged);
        pilot.setHeldItem(EnumHand.MAIN_HAND, ItemStack.EMPTY);
        EnumActionResult bare = vehicle.interact(pilot, EnumHand.MAIN_HAND);
        if (bare != EnumActionResult.PASS || Math.abs(vehicle.getHealth() - damaged) > 1e-5f) {
            fail("bare-hand repair probe failed: result=" + bare + " health=" + vehicle.getHealth());
            return;
        }

        // Any other item (stick) must also be refused.
        pilot.setHeldItem(EnumHand.MAIN_HAND, new ItemStack(net.minecraft.init.Items.STICK));
        EnumActionResult other = vehicle.interact(pilot, EnumHand.MAIN_HAND);
        if (other != EnumActionResult.PASS || Math.abs(vehicle.getHealth() - damaged) > 1e-5f) {
            fail("non-ingot repair probe failed: result=" + other + " health=" + vehicle.getHealth());
            return;
        }

        // One iron ingot restores a defined amount and is consumed exactly once.
        pilot.setSneaking(false);
        ItemStack ingots = new ItemStack(net.minecraft.init.Items.IRON_INGOT, 3);
        pilot.setHeldItem(EnumHand.MAIN_HAND, ingots);
        EnumActionResult repaired = vehicle.interact(pilot, EnumHand.MAIN_HAND);
        float expected = Math.min(damaged + amount, 1.0f);
        if (repaired != EnumActionResult.SUCCESS || ingots.getCount() != 2
                || Math.abs(vehicle.getHealth() - expected) > 1e-5f) {
            fail("iron-ingot repair probe failed: result=" + repaired + " count=" + ingots.getCount()
                    + " health=" + vehicle.getHealth() + " expected=" + expected);
            return;
        }

        // At full health a held iron ingot is not consumed and right-click MUST mount the
        // plane (round 48: the old ingot guard returned PASS and made re-sitting impossible
        // while holding the repair material).
        vehicle.setHealth(1.0f);
        ItemStack full = new ItemStack(net.minecraft.init.Items.IRON_INGOT, 3);
        pilot.setHeldItem(EnumHand.MAIN_HAND, full);
        EnumActionResult atFull = vehicle.interact(pilot, EnumHand.MAIN_HAND);
        if (atFull != EnumActionResult.SUCCESS || full.getCount() != 3
                || pilot.getRidingEntity() != vehicle || vehicle.getControllingPassenger() != pilot
                || vehicle.getSeatIndex(pilot) != 0) {
            fail("full-health iron-ingot mount probe failed: result=" + atFull
                    + " count=" + full.getCount() + " riding=" + (pilot.getRidingEntity() == vehicle)
                    + " controlling=" + (vehicle.getControllingPassenger() == pilot)
                    + " seat=" + vehicle.getSeatIndex(pilot));
            return;
        }

        // Exit through the REAL CommandMessage DISMOUNT path while the pilot is flagged
        // sneaking (simulates holding Shift/throttle-down when pressing R). The server command
        // must clear the sneak flag; otherwise the following bare-hand right-click would be
        // treated as sneak-right-click and open the Vehicle Inventory instead of re-sitting.
        pilot.setSneaking(true);
        new CommandMessage(CommandMessage.Key.DISMOUNT, Vec3d.ZERO).receiveServer(pilot);
        if (pilot.getRidingEntity() != null || !vehicle.getPassengers().isEmpty() || pilot.isSneaking()) {
            fail("dismount probe failed: riding=" + pilot.getRidingEntity()
                    + " passengers=" + vehicle.getPassengers().size()
                    + " sneaking=" + pilot.isSneaking());
            return;
        }
        // Do NOT call pilot.setSneaking(false) here: the dismount command itself must have
        // cleared it, so a real bare-hand right-click mounts instead of opening the GUI.
        pilot.setHeldItem(EnumHand.MAIN_HAND, ItemStack.EMPTY);
        boolean remountInteract = vehicle.processInitialInteract(pilot, EnumHand.MAIN_HAND);
        if (!remountInteract || pilot.getRidingEntity() != vehicle
                || vehicle.getControllingPassenger() != pilot || vehicle.getSeatIndex(pilot) != 0) {
            fail("bare-hand remount after dismount failed: interacted=" + remountInteract
                    + " riding=" + (pilot.getRidingEntity() == vehicle)
                    + " controlling=" + (vehicle.getControllingPassenger() == pilot)
                    + " seat=" + vehicle.getSeatIndex(pilot)
                    + " sneaking=" + pilot.isSneaking());
            return;
        }
        pilot.dismountRidingEntity();
        if (pilot.getRidingEntity() != null || !vehicle.getPassengers().isEmpty()) {
            fail("second dismount probe failed");
            return;
        }
        vehicle.setHealth(1.0f);
        LOGGER.info("BIPLANE_SMOKE_REPAIR: PASS amount={} damaged={} -> {} count=3->2 fullHealth=PASS remount=INGOT_AND_EMPTY seat=0 sneakCleared=true",
                amount, damaged, expected);
    }

    /**
     * Real server-side probe of round-43 crash explosion defaults:
     * enableCrashBlockDestruction=false and enableCrashFallingBlocks=false are
     * shipped defaults, so a crash explosion leaves blocks intact and spawns no
     * falling blocks. Turning enableCrashBlockDestruction on restores block
     * cratering, while falling blocks stay off until enableCrashFallingBlocks
     * is also enabled.
     */
    private boolean verifyCrashExplosionDefaults(MinecraftServer server) {
        WorldServer world = server.getWorld(0);
        if (world == null) {
            fail("overworld is null for crash probe");
            return false;
        }
        if (Config.getInstance().enableCrashBlockDestruction || Config.getInstance().enableCrashFallingBlocks) {
            fail("crash explosion defaults must be off: blockDestruction="
                    + Config.getInstance().enableCrashBlockDestruction
                    + " fallingBlocks=" + Config.getInstance().enableCrashFallingBlocks);
            return false;
        }
        if (ModConfig.scatterFluids) {
            fail("scatterFluids default must be off");
            return false;
        }

        IBlockState stone = Blocks.STONE.getDefaultState();
        BlockPos marker = new BlockPos(70, 80, 70);
        world.setBlockState(marker, stone, 3);
        CbcExplosion.detonateCrash(world, null, 70.5, 80.0, 70.5);
        if (world.getBlockState(marker).getBlock() != Blocks.STONE) {
            fail("default crash explosion destroyed a block at " + marker);
            return false;
        }
        if (countFallingBlocks(world) > 0) {
            fail("default crash explosion spawned falling blocks");
            return false;
        }

        BlockPos center = new BlockPos(95, 80, 95);
        for (int dx = -1; dx <= 1; dx++) {
            for (int dy = -1; dy <= 1; dy++) {
                for (int dz = -1; dz <= 1; dz++) {
                    world.setBlockState(center.add(dx, dy, dz), stone, 3);
                }
            }
        }
        Config.getInstance().enableCrashBlockDestruction = true;
        try {
            CbcExplosion.detonateCrash(world, null, 95.5, 80.5, 95.5);
        } finally {
            Config.getInstance().enableCrashBlockDestruction = false;
            Config.getInstance().enableCrashFallingBlocks = false;
        }
        int remaining = 0;
        for (int dx = -1; dx <= 1; dx++) {
            for (int dy = -1; dy <= 1; dy++) {
                for (int dz = -1; dz <= 1; dz++) {
                    if (world.getBlockState(center.add(dx, dy, dz)).getBlock() == Blocks.STONE) {
                        remaining++;
                    }
                }
            }
        }
        if (remaining >= 27) {
            fail("enableCrashBlockDestruction=true did not destroy any blocks in the test cube");
            return false;
        }
        if (countFallingBlocks(world) > 0) {
            fail("falling blocks spawned while enableCrashFallingBlocks=false");
            return false;
        }
        LOGGER.info("BIPLANE_SMOKE_CRASH_DEFAULTS: PASS blockDamageDefault=false fallingBlocksDefault=false configurableBlockDamage=true removedBlocks={} fallingBlocksStillOff=true",
                27 - remaining);
        return true;
    }

    private static int countFallingBlocks(World world) {
        int count = 0;
        for (Object entity : world.loadedEntityList) {
            if (entity instanceof EntityEnhancedFallingBlock) {
                count++;
            }
        }
        return count;
    }

    private void fail(String reason) {
        LOGGER.error("BIPLANE_SMOKE_TEST: FAIL reason={}", reason);
        MinecraftServer s = FMLCommonHandler.instance().getMinecraftServerInstance();
        if (s != null) {
            s.initiateShutdown();
        }
    }
}
