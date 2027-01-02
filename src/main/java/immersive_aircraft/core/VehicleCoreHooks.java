package immersive_aircraft.core;

import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.network.NetHandlerPlayServer;
import net.minecraft.network.play.client.CPacketVehicleMove;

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

    /**
     * Client-local flag: after dismounting one of our vehicles, hide the local player's
     * sneak state until the physical sneak key is released. Holding Shift while flying is
     * the throttle-down / descend key, NOT a request to crouch; without this, exiting while
     * Shift is still held immediately sends START_SNEAKING and the next right-click on the
     * plane is treated as sneak-right-click and opens the Vehicle Inventory instead of
     * re-sitting. Cleared by ClientMain once movementInput.sneak becomes false.
     */
    private static volatile boolean suppressSneakAfterVehicleDismount;

    private VehicleCoreHooks() {
    }

    public static void setSuppressSneakAfterVehicleDismount(boolean suppress) {
        suppressSneakAfterVehicleDismount = suppress;
    }

    public static boolean isSneakSuppressedAfterVehicleDismount() {
        return suppressSneakAfterVehicleDismount;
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
        if (suppressSneakAfterVehicleDismount) {
            return true;
        }
        if (!(player instanceof Entity)) {
            return false;
        }
        return isVehicleEntity(((Entity) player).getRidingEntity());
    }

    /**
     * Trusted server-side vehicle movement for our client-authoritative aircraft.
     *
     * <p>1.12.2 {@code NetHandlerPlayServer.processVehicleMove} rejects a vehicle move (>10
     * blocks from the last server position) and, instead of accepting it, sends
     * {@code SPacketMoveVehicle} back to the client. The client's vanilla
     * {@code handleMoveVehicle} then teleports the locally predicted aircraft back to the
     * stale server position. During chunk generation the integrated server stalls for a
     * second or more while the client keeps flying at ~0.6 blocks/tick; the first packet after
     * the stall is &gt;10 blocks ahead, every following packet is rejected too (the server
     * position stays frozen), and the client is rubber-banded backwards. That is the "plane
     * flashes when new chunks generate/load" report.</p>
     *
     * <p>The vanilla single-player exemption compares {@code server.getServerOwner()} with
     * the VEHICLE's name, which never matches (our vehicle name is
     * {@code container.immersive_aircraft.vehicle}), so it never applied. Modern Minecraft
     * checks the player's game profile instead, which is why upstream does not snap in
     * single-player. This hook skips the anti-cheat/collision rejection for our vehicles
     * (they are simulated only by the pilot's client anyway) and applies the client position
     * directly, keeping the server entity, the player and chunk tracking in sync without any
     * {@code SPacketMoveVehicle} snap.</p>
     */
    public static void handleTrustedVehicleMove(NetHandlerPlayServer handler, CPacketVehicleMove packet,
                                               Entity vehicle) {
        if (handler == null || packet == null || vehicle == null) {
            return;
        }
        EntityPlayerMP player = handler.player;
        if (player == null) {
            return;
        }
        double x = packet.getX();
        double y = packet.getY();
        double z = packet.getZ();
        float yaw = packet.getYaw();
        float pitch = packet.getPitch();
        if (!Double.isFinite(x) || !Double.isFinite(y) || !Double.isFinite(z)
                || !Float.isFinite(yaw) || !Float.isFinite(pitch)) {
            return;
        }
        double dx = x - vehicle.posX;
        double dy = y - vehicle.posY;
        double dz = z - vehicle.posZ;
        vehicle.setPositionAndRotation(x, y, z, yaw, pitch);
        player.setPositionAndRotation(x, y, z, player.rotationYaw, player.rotationPitch);
        if (player.server != null) {
            player.server.getPlayerList().serverUpdateMovingPlayer(player);
        }
        player.addMovementStat(dx, dy, dz);
    }
}
