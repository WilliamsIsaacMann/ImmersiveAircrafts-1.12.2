package immersive_aircraft.client.particle;

import immersive_aircraft.Main;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.util.ResourceLocation;
import net.minecraft.world.World;
import net.minecraftforge.client.event.TextureStitchEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

/**
 * Client-side registration and spawning for the CBC-textured engine smoke.
 *
 * <p>1.12.2 stitches mod PNGs into the block texture atlas; registering the 10
 * {@code engine_smoke_0..9} sprites in {@link TextureStitchEvent.Pre} makes them
 * available to {@link EngineSmokeParticle} on FX layer 1. All client-only
 * references stay in this class so dedicated-server SideTransformer never sees
 * them from common entity bytecode (only {@link Main.EngineSmokeEmitter} is used
 * on the common side).</p>
 */
@SideOnly(Side.CLIENT)
public final class EngineSmokeClient {
    public static final int FRAME_COUNT = 10;
    /** Start at frame 4 (dark warm-brown smoke), avoiding CBC's bright fire frames 0..3. */
    public static final int FIRST_FRAME = 4;
    public static final int LAST_FRAME = 9;

    private static boolean registered = false;
    private static boolean loggedFirstSpawn = false;
    private static int spawnCount = 0;

    private EngineSmokeClient() {
    }

    public static ResourceLocation spriteName(int frame) {
        return new ResourceLocation(Main.MOD_ID, "particle/engine_smoke_" + frame);
    }

    public static TextureAtlasSprite atlasSprite(int frame) {
        return Minecraft.getMinecraft().getTextureMapBlocks()
                .getAtlasSprite(spriteName(frame).toString());
    }

    public static void install() {
        Main.engineSmokeEmitter = EngineSmokeClient::spawn;
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.register(new Listener());
        installParticleManager();
    }

    /** Vanilla recreates effectRenderer on every world load; keep ours installed. */
    private static void installParticleManager() {
        Minecraft mc = Minecraft.getMinecraft();
        if (mc != null && mc.world != null && !(mc.effectRenderer instanceof EngineSmokeParticleManager)) {
            mc.effectRenderer = new EngineSmokeParticleManager(mc.world, mc.renderEngine);
            Main.LOGGER.info("[immersive_aircraft] engine smoke alpha compositing active: depthMask=false sorted back-to-front");
        }
    }

    /** Spawns a smoke puff on the client; called through {@link Main.EngineSmokeEmitter}. */
    public static void spawn(World world, double x, double y, double z,
                             double vx, double vy, double vz, float scale, float darkness) {
        if (world != null && world.isRemote) {
            Minecraft.getMinecraft().effectRenderer.addEffect(
                    new EngineSmokeParticle(world, x, y, z, vx, vy, vz, scale, darkness));
            spawnCount++;
            if (!loggedFirstSpawn) {
                loggedFirstSpawn = true;
                Main.LOGGER.info(String.format(java.util.Locale.ROOT,
                        "[immersive_aircraft] CBC engine smoke spawned: pos=(%.2f,%.2f,%.2f) scale=%.2f shade=%.2f sprite=%s",
                        x, y, z, scale, darkness, spriteName(FIRST_FRAME)));
            } else if (spawnCount % 200 == 0) {
                Main.LOGGER.info(String.format(java.util.Locale.ROOT,
                        "[immersive_aircraft] CBC engine smoke active: spawned=%d scale=%.2f shade=%.2f",
                        spawnCount, scale, darkness));
            }
        }
    }

    @SideOnly(Side.CLIENT)
    public static final class Listener {
        @SubscribeEvent
        public void onClientTick(TickEvent.ClientTickEvent event) {
            if (event.phase == TickEvent.Phase.START) {
                installParticleManager();
            }
        }

        @SubscribeEvent
        public void onTextureStitch(TextureStitchEvent.Pre event) {
            if (!"textures".equals(event.getMap().getBasePath())) {
                return;
            }
            for (int i = 0; i < FRAME_COUNT; i++) {
                event.getMap().registerSprite(spriteName(i));
            }
            if (!registered) {
                registered = true;
                Main.LOGGER.info("[immersive_aircraft] CBC engine smoke textures stitched: {} frames (engine_smoke_0..9)",
                        FRAME_COUNT);
            }
        }
    }
}
