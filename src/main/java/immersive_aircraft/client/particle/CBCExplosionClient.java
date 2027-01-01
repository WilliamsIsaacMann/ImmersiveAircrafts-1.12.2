package immersive_aircraft.client.particle;

import immersive_aircraft.Main;
import net.minecraft.client.Minecraft;
import net.minecraft.client.particle.ParticleManager;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.renderer.texture.TextureMap;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.ResourceLocation;
import net.minecraft.world.World;
import net.minecraftforge.client.event.TextureStitchEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

import java.util.Locale;
import java.util.Random;

/**
 * Client-side registration and spawning of the Create Big Cannons shell explosion cloud.
 *
 * <p>The 11 verbatim CBC {@code explosion_smoke_0..10.png} frames are stitched into the
 * 1.12.2 block atlas via {@link TextureStitchEvent.Pre}; frames 0..3 form the warm bright
 * fireball and frames 4..10 form the billowing charcoal smoke plume. Puffs are rendered by
 * {@link CBCExplosionParticleManager} with the proven smoke fix (back-to-front sorting and
 * {@code depthMask(false)}), so translucent smoke never hides smoke behind it.</p>
 */
@SideOnly(Side.CLIENT)
public final class CBCExplosionClient {
    public static final int FRAME_COUNT = 11;
    public static final int FIREBALL_FRAMES = 4;
    public static final int FIRST_SMOKE_FRAME = 4;
    public static final int LAST_FRAME = 10;

    private static boolean stitched = false;
    private static boolean loggedFirstSpawn = false;
    private static int explosionCount = 0;

    private CBCExplosionClient() {
    }

    public static ResourceLocation spriteName(int frame) {
        return new ResourceLocation(Main.MOD_ID, "particle/explosion_smoke_" + frame);
    }

    public static TextureAtlasSprite atlasSprite(int frame) {
        return Minecraft.getMinecraft().getTextureMapBlocks()
                .getAtlasSprite(spriteName(Math.max(0, Math.min(LAST_FRAME, frame))).toString());
    }

    /** Installs atlas stitch and particle manager hooks from ClientMain.postLoad(). */
    public static void install() {
        MinecraftForge.EVENT_BUS.register(new Listener());
        installParticleManager();
    }

    /** Vanilla recreates effectRenderer on every world load; keep ours installed. */
    private static void installParticleManager() {
        Minecraft mc = Minecraft.getMinecraft();
        if (mc != null && mc.world != null && !(mc.effectRenderer instanceof CBCExplosionParticleManager)) {
            mc.effectRenderer = new CBCExplosionParticleManager(mc.world, mc.renderEngine);
            Main.LOGGER.info("[immersive_aircraft] CBC shell explosion smoke fix active: depthMask=false sorted back-to-front");
        }
    }

    /**
     * Spawns a deterministic CBC shell explosion cloud on the client.
     *
     * @return number of CBC smoke/fireball puffs emitted
     */
    public static int spawn(World world, double x, double y, double z, float radius, int seed) {
        if (world == null || !world.isRemote) {
            return 0;
        }
        installParticleManager();
        ParticleManager manager = Minecraft.getMinecraft().effectRenderer;
        Random random = new Random(seed);
        float spread = Math.max(radius, 1.0f) * 2.2f;
        int puffs = 0;

        // Dense initial fireball: frames 0..3, warm orange-white tint, fast outward velocity.
        for (int i = 0; i < 24; i++) {
            double theta = random.nextDouble() * Math.PI * 2.0d;
            double phi = Math.acos(2.0d * random.nextDouble() - 1.0d);
            double speed = (0.08d + 0.30d * random.nextDouble()) * spread;
            double vx = Math.sin(phi) * Math.cos(theta) * speed;
            double vy = Math.cos(phi) * speed + 0.05d * spread;
            double vz = Math.sin(phi) * Math.sin(theta) * speed;
            double ox = x + (random.nextDouble() - 0.5d) * spread * 0.5d;
            double oy = y + (random.nextDouble() - 0.5d) * spread * 0.5d;
            double oz = z + (random.nextDouble() - 0.5d) * spread * 0.5d;
            manager.addEffect(new CBCExplosionSmokeParticle(world, ox, oy, oz, vx, vy, vz,
                    2.2f + random.nextFloat() * 2.2f, 1.0f, 0.92f,
                    random.nextInt(FIREBALL_FRAMES), true, random));
            puffs++;
        }

        // Billowing dark-smoke plume: frames 4..6 progressing to 10, rising buoyancy, 1.5..3x radius.
        for (int i = 0; i < 60; i++) {
            double theta = random.nextDouble() * Math.PI * 2.0d;
            double dist = Math.sqrt(random.nextDouble()) * spread * (1.5d + 1.5d * random.nextDouble());
            double ox = x + Math.cos(theta) * dist;
            double oy = y + (random.nextDouble() - 0.35d) * spread * 1.4d;
            double oz = z + Math.sin(theta) * dist;
            double vx = Math.cos(theta) * (0.03d + 0.09d * random.nextDouble()) * spread;
            double vy = 0.04d + random.nextDouble() * 0.14d;
            double vz = Math.sin(theta) * (0.03d + 0.09d * random.nextDouble()) * spread;
            manager.addEffect(new CBCExplosionSmokeParticle(world, ox, oy, oz, vx, vy, vz,
                    2.4f + random.nextFloat() * 3.6f, 0.42f + 0.40f * random.nextFloat(),
                    0.55f + 0.35f * random.nextFloat(),
                    FIRST_SMOKE_FRAME + random.nextInt(3), false, random));
            puffs++;
        }

        // Blast flash sparks: vanilla flame/explosion particles (no range gate).
        for (int i = 0; i < 18; i++) {
            world.spawnParticle(i % 2 == 0 ? EnumParticleTypes.FLAME : EnumParticleTypes.EXPLOSION_NORMAL,
                    x + (random.nextDouble() - 0.5d) * spread,
                    y + (random.nextDouble() - 0.5d) * spread,
                    z + (random.nextDouble() - 0.5d) * spread,
                    (random.nextDouble() - 0.5d) * 0.30d * spread,
                    random.nextDouble() * 0.22d * spread,
                    (random.nextDouble() - 0.5d) * 0.30d * spread);
        }

        explosionCount++;
        if (!loggedFirstSpawn) {
            loggedFirstSpawn = true;
            Main.LOGGER.info(String.format(Locale.ROOT,
                    "[immersive_aircraft] CBC shell explosion spawned: pos=(%.2f,%.2f,%.2f) puffs=%d radius=%.2f smokeFix=depthMaskFalseSorted",
                    x, y, z, puffs, radius));
        } else if (explosionCount % 10 == 0) {
            Main.LOGGER.info(String.format(Locale.ROOT,
                    "[immersive_aircraft] CBC shell explosion active: explosions=%d puffs=%d radius=%.2f smokeFix=depthMaskFalseSorted",
                    explosionCount, puffs, radius));
        }
        return puffs;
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
            TextureMap map = event.getMap();
            for (int i = 0; i < FRAME_COUNT; i++) {
                map.registerSprite(spriteName(i));
            }
            if (!stitched) {
                stitched = true;
                Main.LOGGER.info("[immersive_aircraft] CBC shell explosion smoke textures stitched: {} frames (explosion_smoke_0..10)",
                        FRAME_COUNT);
            }
        }
    }
}
