package immersive_aircraft.core;

import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;

/**
 * Runtime hooks invoked from the classes patched by {@link ImmersiveAircraftTransformer}.
 *
 * <p>IMPORTANT: this class is loaded in the launch class loader before the mod's own classes
 * are initialised, and must not reference client-only classes or anything from the mod
 * package. It recognises the mod's {@code VehicleEntity} by walking the class hierarchy of
 * the ridden entity's runtime class name, so no mod class is loaded by the coremod side.</p>
 */
public final class VehicleCoreHooks {
    private static final String VEHICLE_ENTITY = "immersive_aircraft.entity.VehicleEntity";

    private VehicleCoreHooks() {
    }

    /** True when {@code entity} is an instance of (a subclass of) {@code immersive_aircraft.entity.VehicleEntity}. */
    public static boolean isVehicleEntity(Entity entity) {
        if (entity == null) {
            return false;
        }
        for (Class<?> type = entity.getClass(); type != null; type = type.getSuperclass()) {
            if (VEHICLE_ENTITY.equals(type.getName())) {
                return true;
            }
        }
        return false;
    }

    /**
     * Replacement for the {@code this.isSneaking()} call inside
     * {@code EntityPlayer.updateRidden()} (1.12.2 MCP name, SRG func_70098_U).
     *
     * <p>Vanilla dismounts with {@code if (!world.isRemote && isSneaking() && isRiding())
     * dismountRidingEntity(); setSneaking(false);}. Upstream
     * {@code PlayerEntityMixin.wantsToStopRiding} returns false while the root vehicle is a
     * VehicleEntity, so Shift/down (which is also the biplane throttle-down key) never ejects
     * the pilot. Returning false here while riding a vehicle gives the same behavior.</p>
     */
    public static boolean isSneakingForVehicleDismount(EntityPlayer player) {
        if (player == null) {
            return false;
        }
        return player.isSneaking() && !isVehicleEntity(player.getRidingEntity());
    }

    /**
     * Prefix hook for {@code EntityPlayerSP.isSneaking()} (SRG func_70093_af): while riding a
     * vehicle the local player's sneak state is hidden (upstream
     * {@code ClientPlayerEntityMixin.isCrouching} returns false for vehicle riders). This also
     * stops the client from sending START_SNEAKING while the player holds Shift to descend.
     * Takes Object so this class never references the client-only EntityPlayerSP type.
     */
    public static boolean hidesSneakWhileRiding(Object player) {
        if (!(player instanceof Entity)) {
            return false;
        }
        return isVehicleEntity(((Entity) player).getRidingEntity());
    }
}
