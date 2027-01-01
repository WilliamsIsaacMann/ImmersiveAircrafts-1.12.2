package immersive_aircraft.cbc;

import immersive_aircraft.Main;
import net.minecraft.client.Minecraft;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.client.registry.RenderingRegistry;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/**
 * Client-side hook for the verbatim Create Big Cannons / Create TNT explosion
 * visuals (blast wave, camera shake, smoke plume, blast-ray streaks and boom).
 *
 * <p>Called only from the client proxy {@code ClientMain.preInit()} so
 * dedicated servers never load any client-only particle/render classes.
 * The explosion packet's main-thread handling matches the original
 * {@code SpawnExplosionMessage.Handler.onMessage}: apply the per-player
 * knockback on the client (player motion is client-authoritative in 1.12.2),
 * then spawn the blast-wave and cloud controller particles.</p>
 */
@SideOnly(Side.CLIENT)
public final class CbcExplosionClient {
    private static final Logger LOGGER = LogManager.getLogger(Main.MOD_ID);

    private CbcExplosionClient() {
    }

    /** Registers the falling-block renderer, camera shake and deferred smoke passes. */
    public static void register() {
        RenderingRegistry.registerEntityRenderingHandler(EntityEnhancedFallingBlock.class,
                RenderEnhancedFallingBlock::new);
        MinecraftForge.EVENT_BUS.register(new CameraShakeHandler());
        MinecraftForge.EVENT_BUS.register(new SmokeRenderHandler());
        LOGGER.info("[immersive_aircraft] CBC explosion client visuals registered");
    }

    /**
     * Main-thread scheduled handling of {@link SpawnExplosionMessage}, ported
     * verbatim from the original {@code SpawnExplosionMessage.Handler.onMessage}.
     */
    public static void onSpawnExplosionMessage(SpawnExplosionMessage message) {
        Minecraft.getMinecraft().addScheduledTask(() -> {
            EntityPlayer player = Minecraft.getMinecraft().player;
            if (player == null) {
                return;
            }
            player.motionX += message.getKnockbackX();
            player.motionY += message.getKnockbackY();
            player.motionZ += message.getKnockbackZ();
            ShellExplosionEffects.spawnShellExplosion(message.getX(), message.getY(), message.getZ(),
                    message.getPower(), message.isPlume());
        });
    }
}
