package immersive_aircraft.cbc;

import immersive_aircraft.ImmersiveAircraftMod;
import immersive_aircraft.Main;
import immersive_aircraft.config.Config;
import java.io.File;
import java.util.List;
import net.minecraft.entity.Entity;
import net.minecraft.entity.item.EntityTNTPrimed;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.world.World;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.event.FMLPreInitializationEvent;
import net.minecraftforge.fml.common.registry.EntityRegistry;
import org.apache.logging.log4j.Logger;

/**
 * Common bootstrap and crash-detonation entry point for the verbatim 1:1 port
 * of the Create Big Cannons / Create TNT 1.12.2 explosion engine.
 */
public final class CbcExplosion {
    public static final Logger LOGGER = Main.LOGGER;
    private static final int FALLING_BLOCK_NET_ID = 10;

    private CbcExplosion() {
    }

    public static void preInit(FMLPreInitializationEvent event) {
        ModConfig.load(new File(event.getModConfigurationDirectory(), "immersive_aircraft_cbc.txt"));
        ModNetwork.register();
        EntityRegistry.registerModEntity(Main.locate("enhanced_falling_block"),
                EntityEnhancedFallingBlock.class, "enhanced_falling_block",
                FALLING_BLOCK_NET_ID, ImmersiveAircraftMod.instance, 64, 20, true);
        MinecraftForge.EVENT_BUS.register(new BlockCollapseHandler());
        LOGGER.info("[immersive_aircraft] CBC 1.12.2 explosion engine active: blockPower={} entityPower={} blockDamageDefault={} fallingBlocksDefault={}",
                ModConfig.blockPower, ModConfig.entityPower,
                Config.getInstance().enableCrashBlockDestruction,
                Config.getInstance().enableCrashFallingBlocks);
    }

    /**
     * Mirrors the TNT branch of the original ExplosionEventHandler.onExplosionStart verbatim,
     * except that block destruction and falling blocks are each opt-in via the main mod config
     * (both default OFF, so a crash is a visual + entity-damage blast with no terrain damage).
     */
    public static void detonateCrash(World world, Entity exploder, double x, double y, double z) {
        float powerMult = 1.0F + world.rand.nextFloat() * 2.0F;
        boolean blockDamage = Config.getInstance().enableCrashBlockDestruction;
        boolean fallingBlocks = Config.getInstance().enableCrashFallingBlocks;
        float blockPower = blockDamage ? ModConfig.blockPower * powerMult : 0.0F;
        float entityPower = ModConfig.entityPower * powerMult;
        float particlePower = ModConfig.tntStrength * (1.0F + (powerMult - 1.0F) * 0.25F);

        EnhancedExplosion enhancedExplosion = new EnhancedExplosion(world, exploder, x, y, z,
                blockPower, entityPower, false, blockDamage, particlePower);
        enhancedExplosion.doExplosionA();
        enhancedExplosion.doExplosionB(true);

        float chainRadius = 0.0F;
        if (blockDamage) {
            // Only chain-detonate nearby primed TNT when block destruction is enabled: a
            // chain blast would otherwise break blocks even though the crash itself must not.
            chainRadius = Math.max(blockPower, entityPower) * 2.0F + 4.0F;
            List<EntityTNTPrimed> chained = world.getEntitiesWithinAABB(EntityTNTPrimed.class,
                    new AxisAlignedBB(x - chainRadius, y - chainRadius, z - chainRadius,
                            x + chainRadius, y + chainRadius, z + chainRadius));
            for (EntityTNTPrimed tnt : chained) {
                tnt.setFuse(0);
            }
        }
        LOGGER.info("[immersive_aircraft] CBC crash detonation at ({}, {}, {}): blockDamage={} fallingBlocks={} blockPower={} entityPower={} particlePower={} chainRadius={}",
                x, y, z, blockDamage, fallingBlocks, blockPower, entityPower, particlePower, chainRadius);
    }
}
