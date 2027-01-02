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
 *       The port cancelled Forge's {@code RenderGameOverlayEvent.Pre(HEALTH)}, which hid the
 *       player's own red vanilla hearts. The fix keeps HEALTH uncancelled so the player's
 *       hearts stay visible on the left, and draws the aircraft health bar on the right side
 *       of the SAME row 39 from the mod's own 64x64 {@code textures/gui/icons.png} (upstream
 *       coordinates: container 52,9, full 0,0, half 10,0). Row 39 is the 1.12.2 mount-health
 *       row while riding: Forge hides hunger while riding, so the right half of that row is
 *       free (row 49 would stack a second, unnecessary row of hearts above it).
 *       Forge binds {@code Gui.ICONS} BEFORE firing {@code Pre(HEALTH)} and does not bind it
 *       again afterwards; {@code renderArmor} reuses that binding. After drawing with the mod
 *       atlas, {@code renderVehicleHealth} therefore re-binds {@code Gui.ICONS} so the player's
 *       own hearts and armor do not sample {@code icons.png} and turn into black pixels.</li>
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
    void healthOverlayKeepsPlayerHeartsAndUsesOwnIconsTextureOnRow39() throws IOException {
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
        assertTrue(branch.contains("renderVehicleHealth(canvas, 39)"),
                "aircraft health must share the health row 39 (right side; hunger is hidden while riding)");
        assertFalse(branch.contains("renderVehicleHealth(canvas, 49)"),
                "row 49 would stack a second row of hearts above the health row");

        String overlay = source("client/OverlayRenderer.java");
        assertTrue(overlay.contains("ICONS_TEX = immersive_aircraft.Main.locate(\"textures/gui/icons.png\")"),
                "aircraft health must use the mod's own 64x64 textures/gui/icons.png atlas");
        assertTrue(overlay.contains("blit(ICONS_TEX, x, y, u, 9, 9, 9, 64, 64)"),
                "empty container sprite is at u=52, v=9 in the mod icons.png (64x64)");
        assertTrue(overlay.contains("blit(ICONS_TEX, x, y, 0, 0, 9, 9, 64, 64)"),
                "full aircraft heart sprite is at (0,0) in the mod icons.png (64x64)");
        assertTrue(overlay.contains("blit(ICONS_TEX, x, y, 10, 0, 9, 9, 64, 64)"),
                "half aircraft heart sprite is at (10,0) in the mod icons.png (64x64)");
        assertTrue(overlay.contains("blit(ICONS_TEX"),
                "aircraft health sprites must be drawn from the mod ICONS_TEX atlas");
        assertFalse(overlay.contains("blit(net.minecraft.client.gui.Gui.ICONS")
                        || overlay.contains("blit(Gui.ICONS"),
                "aircraft health must not draw sprites from the vanilla red-heart atlas");
        assertFalse(overlay.contains("HEART_TEX"),
                "the round-44 vanilla HEART_TEX override must be gone");

        int aircraftHealthDraw = overlay.indexOf("INSTANCE.renderAircraftHealth(");
        int restoreVanillaAtlas = overlay.indexOf("bindTexture(net.minecraft.client.gui.Gui.ICONS)");
        assertTrue(restoreVanillaAtlas > aircraftHealthDraw && aircraftHealthDraw >= 0,
                "after drawing the aircraft health bar with the mod atlas, renderVehicleHealth "
                + "must re-bind vanilla Gui.ICONS: Forge binds it before Pre(HEALTH) and does "
                + "not bind it again for the player's hearts/armor, which otherwise sample icons.png");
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
