package immersive_aircraft.entity;

import immersive_aircraft.Items;
import immersive_aircraft.Main;
import immersive_aircraft.entity.misc.TrailDescriptor;
import immersive_aircraft.util.math.Matrix4f;
import net.minecraft.item.Item;
import net.minecraft.world.World;

/** The Biplane: exact upstream trail width, alternating smoke emitters, zoom 3.0. */
public class BiplaneEntity extends AirplaneEntity {
    private static boolean loggedSmokeTelemetry = false;

    public BiplaneEntity(World world) {
        super(world, true);
    }

    @Override
    public float getBaseTrailWidth(Matrix4f transform, int index, TrailDescriptor trail) {
        return (float) (Math.sqrt(new net.minecraft.util.math.Vec3d(motionX, motionY, motionZ).length())
                * (0.5f - (pressingInterpolatedX.getSmooth() * trail.x()) * 0.025f) - 0.25f);
    }

    @Override
    public Item asItem() {
        return Items.BIPLANE.get();
    }

    @Override
    public void tick() {
        super.tick();

        if (!loggedSmokeTelemetry) {
            loggedSmokeTelemetry = true;
            Main.LOGGER.info(String.format(java.util.Locale.ROOT,
                    "[immersive_aircraft] biplane smoke telemetry: pos=(%.1f,%.1f,%.1f) health=%.2f power=%.2f start<=70%% critical<=20%% emitter=%b",
                    posX, posY, posZ, getHealth(), getEnginePower(), Main.engineSmokeEmitter != null));
        }

        float sign = ticksExisted % 2 == 0 ? -1.0f : 1.0f;
        emitSmokeParticle(0.325f * sign, 0.5f, 0.8f, 0.2f * sign, 0.0f, 0.0f);
        // Below 20% health both exhausts pour continuous engine smoke, even if off.
        if (getHealth() <= EngineVehicle.SMOKE_CRITICAL_HEALTH) {
            emitSmokeParticle(0.325f * -sign, 0.5f, 0.8f, 0.2f * -sign, 0.0f, 0.0f);
        }
    }

    /** Broken/damaged biplane: thick CBC-textured smoke from both engine exhausts, never fire. */
    @Override
    public void emitDamageSmoke() {
        float sign = ticksExisted % 2 == 0 ? -1.0f : 1.0f;
        emitSmokeParticle(0.325f * sign, 0.5f, 0.8f, 0.2f * sign, 0.0f, 0.0f);
        if (getHealth() < 0.6f) {
            emitSmokeParticle(0.325f * -sign, 0.5f, 0.8f, 0.2f * -sign, 0.0f, 0.0f);
        }
    }

    @Override
    public double getZoom() {
        return 3.0;
    }
}
