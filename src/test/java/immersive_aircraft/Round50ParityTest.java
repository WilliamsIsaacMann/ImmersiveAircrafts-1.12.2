package immersive_aircraft;

import immersive_aircraft.core.VehicleCoreHooks;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Round 50 regression guards for the intermittent "after exiting, right-click opens the
 * plane's inventory/GUI instead of letting me sit back in" report:
 *
 * <p>Cause: while flying, Shift is the throttle-down/descend key and the local player's
 * sneak state is intentionally hidden by the coremod. Exiting with Shift still held makes
 * vanilla's next client tick send START_SNEAKING; right-clicking the plane is then a
 * sneak-right-click, which upstream maps to opening Vehicle Inventory
 * ({@code InventoryVehicleEntity.interact}: {@code !world.isRemote && player.isSneaking()
 * && player.getRidingEntity() != this -> openInventory}).</p>
 *
 * <p>Fix: after dismounting a VehicleEntity, the client hides sneak until
 * {@code movementInput.sneak} becomes false (coremod hook {@code hidesSneakWhileRiding}).
 * The server DISMOUNT command also clears {@code player.setSneaking(false)} defensively.
 * The server smoke probe exits via the real CommandMessage while flagged sneaking and
 * verifies the flag is cleared and bare-hand right-click remounts into seat 0.</p>
 */
class Round50ParityTest {
    private static final String ROOT = "src/main/java/immersive_aircraft/";

    private static String source(String relativePath) throws IOException {
        Path path = Paths.get(ROOT + relativePath);
        return new String(Files.readAllBytes(path), StandardCharsets.UTF_8);
    }

    @Test
    void suppressFlagHidesSneakUntilCleared() {
        try {
            VehicleCoreHooks.setSuppressSneakAfterVehicleDismount(true);
            assertTrue(VehicleCoreHooks.isSneakSuppressedAfterVehicleDismount());
            assertTrue(VehicleCoreHooks.hidesSneakWhileRiding(null),
                    "suppression flag must hide sneak even when no vehicle/player is passed");
            VehicleCoreHooks.setSuppressSneakAfterVehicleDismount(false);
            assertFalse(VehicleCoreHooks.isSneakSuppressedAfterVehicleDismount());
            assertFalse(VehicleCoreHooks.hidesSneakWhileRiding(null));
        } finally {
            VehicleCoreHooks.setSuppressSneakAfterVehicleDismount(false);
        }
    }

    @Test
    void clientSuppressesSneakAfterDismountUntilKeyReleased() throws IOException {
        String client = source("ClientMain.java");
        assertTrue(client.contains("VehicleCoreHooks.setSuppressSneakAfterVehicleDismount(held)"),
                "handleMountChange must set the post-dismount sneak suppression from movementInput.sneak");
        assertTrue(client.contains("boolean wasVehicle = lastMountedVehicle instanceof VehicleEntity;"),
                "handleMountChange must detect a transition away from a VehicleEntity");
        assertTrue(client.contains("if (wasVehicle && !(vehicle instanceof VehicleEntity))"),
                "suppression must only trigger when exiting our vehicle");
        assertTrue(client.contains("!player.movementInput.sneak")
                        && client.contains("VehicleCoreHooks.setSuppressSneakAfterVehicleDismount(false)"),
                "suppression must clear once the physical sneak key is released");

        String hooks = source("core/VehicleCoreHooks.java");
        int hook = hooks.indexOf("public static boolean hidesSneakWhileRiding");
        assertTrue(hook >= 0, "hidesSneakWhileRiding hook must exist");
        String body = hooks.substring(hook);
        assertTrue(body.contains("if (suppressSneakAfterVehicleDismount)"),
                "EntityPlayerSP.isSneaking hook must return false while suppression is active");
    }

    @Test
    void serverDismountClearsSneakingAndSmokeCoversIt() throws IOException {
        String command = source("network/c2s/CommandMessage.java");
        int dismount = command.indexOf("player.dismountRidingEntity();");
        int clearSneak = command.indexOf("player.setSneaking(false);");
        assertTrue(dismount >= 0 && clearSneak > dismount,
                "CommandMessage DISMOUNT must clear the server-side sneak flag after dismounting");
        int clearCooldown = command.indexOf("player.setJumping(false);");
        assertTrue(clearCooldown > dismount,
                "CommandMessage must still reset jumping state on dismount");

        String smoke = source("SmokeTest.java");
        assertTrue(smoke.contains("pilot.setSneaking(true);")
                        && smoke.contains("new CommandMessage(CommandMessage.Key.DISMOUNT, Vec3d.ZERO).receiveServer(pilot)"),
                "server smoke must exit via the real CommandMessage DISMOUNT path while flagged sneaking");
        assertTrue(smoke.contains("|| pilot.isSneaking()"),
                "server smoke must assert that DISMOUNT cleared the pilot's sneak flag");
        assertTrue(smoke.contains("sneakCleared=true"),
                "smoke PASS marker should record the sneak clear verification");
    }
}
