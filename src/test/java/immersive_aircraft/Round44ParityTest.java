package immersive_aircraft;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Regression guards for the round-44 fixes (user reports in Prism "1.12.2 survival"):
 *
 * <ol>
 *   <li><b>Hearts were black strips instead of the player's hearts while in the plane.</b>
 *       The port cancelled Forge's {@code RenderGameOverlayEvent.Pre(HEALTH)} and drew the
 *       aircraft health bar at row 39 from the mod's upstream {@code icons.png} (a 64x64
 *       grayscale/black heart atlas with no empty-heart container). That hid the player's own
 *       red vanilla hearts and put black sprites on top of the hunger bar. Upstream draws the
 *       vehicle-health row in addition to the player's hearts; the port now leaves HEALTH
 *       uncancelled and draws red vanilla heart sprites ({@code Gui.ICONS}: container 16,0,
 *       full 52,0, half 61,0 at 256x256) on row 49 above the hunger bar.</li>
 *   <li><b>The plane flashed when new chunks generated/loaded.</b> Two causes:
 *       (a) {@code BBModelRenderer.smoothLight} sampled a trilinear cube without checking
 *       {@code World.isBlockLoaded}; 1.12.2 returns the EnumSkyBlock default for unloaded
 *       chunks (SKY=15, BLOCK=0), so a corner in a generating chunk snapped the plane to full
 *       brightness (or dropped its torch light in the End) for a frame. Unloaded corners are
 *       now skipped and weights renormalized.
 *       (b) 1.12.2 {@code NetHandlerPlayServer.processVehicleMove} rejects moves more than 10
 *       blocks from the server position and sends {@code SPacketMoveVehicle}, which vanilla
 *       {@code NetHandlerPlayClient.handleMoveVehicle} applies as a hard teleport. After a
 *       chunk-generation server stall the client (>10 blocks ahead at cruise speed) was
 *       rubber-banded backwards. The coremod now routes player-piloted {@code VehicleEntity}
 *       moves through {@code VehicleCoreHooks.handleTrustedVehicleMove}, updating entity,
 *       player and chunk tracking directly without any correction packet.</li>
 * </ol>
 */
class Round44ParityTest {
    private static final String ROOT = "src/main/java/immersive_aircraft/";

    private static String source(String relativePath) throws IOException {
        Path path = Paths.get(ROOT + relativePath);
        return new String(Files.readAllBytes(path), StandardCharsets.UTF_8);
    }

    @Test
    void healthOverlayKeepsPlayerHeartsAndUsesRedVanillaSprites() throws IOException {
        String press = source("ClientMain.java");
        int health = press.indexOf("ElementType.HEALTH");
        assertTrue(health >= 0, "ClientMain must still hook RenderGameOverlayEvent HEALTH");
        String branch = press.substring(health);
        int nextHandler = branch.indexOf("@SubscribeEvent");
        if (nextHandler >= 0) {
            branch = branch.substring(0, nextHandler);
        }
        assertFalse(branch.contains("setCanceled(true)"),
                "HEALTH must not be cancelled: the player's own red hearts must stay visible");
        assertTrue(branch.contains("renderVehicleHealth(canvas, 49)"),
                "aircraft health must be drawn on row 49, above the hunger bar (row 39)");

        String overlay = source("client/OverlayRenderer.java");
        assertTrue(overlay.contains("net.minecraft.client.gui.Gui.ICONS"),
                "aircraft health must use the vanilla 1.12.2 GUI icons atlas (red hearts)");
        assertTrue(overlay.contains("blit(HEART_TEX, x, y, 16, 0, 9, 9, 256, 256)"),
                "empty heart container sprite is at (16,0) in vanilla Gui.ICONS");
        assertTrue(overlay.contains("blit(HEART_TEX, x, y, 52, 0, 9, 9, 256, 256)"),
                "full red heart sprite is at (52,0) in vanilla Gui.ICONS");
        assertTrue(overlay.contains("blit(HEART_TEX, x, y, 61, 0, 9, 9, 256, 256)"),
                "half red heart sprite is at (61,0) in vanilla Gui.ICONS");
        assertFalse(overlay.contains("textures/gui/icons.png"),
                "the upstream grayscale icons.png atlas must not render the health bar");
    }

    @Test
    void aircraftLightSamplingSkipsUnloadedChunksAndRenormalizes() throws IOException {
        String renderer = source("client/render/entity/renderer/utils/BBModelRenderer.java");
        int smooth = renderer.indexOf("private static int smoothLight");
        assertTrue(smooth >= 0, "BBModelRenderer.smoothLight must exist");
        String method = renderer.substring(smooth);
        assertTrue(method.contains("isBlockLoaded(pos)"),
                "smoothLight must skip positions in unloaded chunks (default sky light 15 there)");
        assertTrue(method.contains("totalWeight"),
                "smoothLight must renormalize weights over the loaded corners only");
        assertTrue(method.contains("sky / totalWeight") && method.contains("block / totalWeight"),
                "sky and block light must be divided by the loaded weight sum");
        assertTrue(renderer.contains("int eye = smoothLight")
                        && renderer.contains("if (eye >= 0)"),
                "lightFor must ignore samples that had no loaded corners");
    }

    @Test
    void serverTrustsPlayerPilotedVehicleMovement() throws IOException {
        String hooks = source("core/VehicleCoreHooks.java");
        assertTrue(hooks.contains("handleTrustedVehicleMove"),
                "VehicleCoreHooks must expose the trusted aircraft move handler");
        assertTrue(hooks.contains("serverUpdateMovingPlayer"),
                "trusted vehicle movement must update player chunk/entity tracking");
        assertTrue(hooks.contains("vehicle.setPositionAndRotation")
                        && hooks.contains("player.setPositionAndRotation"),
                "trusted vehicle movement must apply the client position to vehicle and player");
        assertTrue(hooks.contains("player.addMovementStat"),
                "trusted vehicle movement should keep movement statistics/hunger consistent");
        assertFalse(hooks.contains("new SPacketMoveVehicle"),
                "the trusted path must not construct SPacketMoveVehicle corrections");

        String transformer = source("core/ImmersiveAircraftTransformer.java");
        assertTrue(transformer.contains("processVehicleMove") && transformer.contains("func_184338_a"),
                "transformer must match MCP and SRG names of NetHandlerPlayServer.processVehicleMove");
        assertTrue(transformer.contains("field_184355_r"),
                "transformer must recognise the SRG field name of lowestRiddenEnt");
        assertTrue(transformer.contains("handleTrustedVehicleMove"),
                "transformer must inject the trusted vehicle move hook");
    }
}
