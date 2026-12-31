package immersive_aircraft;

import immersive_aircraft.entity.BiplaneEntity;
import net.minecraft.util.ResourceLocation;
import net.minecraft.world.World;
import net.minecraftforge.fml.common.registry.EntityRegistry;

/**
 * 1.12.2 entity registration. Only the Biplane is registered, matching the
 * upstream EntityType definition: sized (1.75f, 0.85f), tracking range 12,
 * update interval 3, no spawning egg.
 */
public final class Entities {
    public static final ResourceLocation BIPLANE = Main.locate("biplane");
    public static final int BIPLANE_NET_ID = 1;
    // Upstream clientTrackingRange(12) is in CHUNKS; 1.12.2 EntityTrackerEntry
    // compares range in BLOCKS, so 12 chunks = 192 blocks.
    public static final int BIPLANE_TRACKING_RANGE = 12 * 16;
    public static final int BIPLANE_UPDATE_INTERVAL = 3;

    private Entities() {
    }

    public static BiplaneEntity create(World world) {
        return new BiplaneEntity(world);
    }

    public static void bootstrap() {
        // EntityRegistry registration requires the @Mod instance; called from ImmersiveAircraftMod.init.
    }

    public static void register(Object mod) {
        EntityRegistry.registerModEntity(BIPLANE, BiplaneEntity.class, "biplane",
                BIPLANE_NET_ID, mod, BIPLANE_TRACKING_RANGE, BIPLANE_UPDATE_INTERVAL, false);
    }
}
