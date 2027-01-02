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
 * Round 47/48 regression guards:
 *
 * <ul>
 *   <li><b>Player hearts and armor rendered as black pixels after the round-46 aircraft
 *       health change.</b> Forge 1.12.2 {@code GuiIngameForge.renderHealth} binds
 *       {@code Gui.ICONS} BEFORE firing {@code RenderGameOverlayEvent.Pre(HEALTH)} and never
 *       re-binds it; {@code renderArmor} then reuses that binding. Drawing the aircraft bar
 *       from the mod's 64x64 {@code icons.png} left that atlas bound, so the player's hearts
 *       and armor sampled it with vanilla 256x256 UVs. {@code renderVehicleHealth} must
 *       re-bind vanilla {@code Gui.ICONS} after drawing the aircraft bar.</li>
 *   <li><b>Cannot right-click to re-sit in the plane after exiting.</b> Two blockers:
 *       (a) the round-41 iron-ingot repair rule returned {@code PASS} whenever a player held
 *       an iron ingot, so right-clicking with the repair material selected (common right
 *       after repairing) never mounted; (b) vanilla 1.12.2 {@code Entity.removePassenger}
 *       sets the dismounted passenger's {@code rideCooldown} to 60 ticks, making an
 *       immediate remount fail {@code Entity.canBeRidden}. The ingot guard is removed and
 *       {@code VehicleEntity.removePassenger} clears {@code rideCooldown} after super.</li>
 * </ul>
 */
class Round48ParityTest {
    private static final String ROOT = "src/main/java/immersive_aircraft/";

    private static String source(String relativePath) throws IOException {
        Path path = Paths.get(ROOT + relativePath);
        return new String(Files.readAllBytes(path), StandardCharsets.UTF_8);
    }

    @Test
    void vanillaAtlasIsReboundAfterDrawingAircraftHealth() throws IOException {
        String overlay = source("client/OverlayRenderer.java");
        int aircraftHealthDraw = overlay.indexOf("INSTANCE.renderAircraftHealth(");
        int restoreVanillaAtlas = overlay.indexOf("bindTexture(net.minecraft.client.gui.Gui.ICONS)");
        assertTrue(aircraftHealthDraw >= 0 && restoreVanillaAtlas > aircraftHealthDraw,
                "renderVehicleHealth must re-bind vanilla Gui.ICONS after drawing the aircraft bar "
                        + "so vanilla player hearts and armor do not sample icons.png");
    }

    @Test
    void vehicleInteractionAllowsImmediateRemountWhileHoldingIngots() throws IOException {
        String vehicle = source("entity/VehicleEntity.java");
        assertFalse(vehicle.contains("if (hasIngot) {"),
                "holding iron ingots must not short-circuit interact to PASS; healthy-plane "
                        + "right-click must still mount the plane");
        assertTrue(vehicle.contains("return player.startRiding(this) ? EnumActionResult.SUCCESS : EnumActionResult.PASS;"),
                "interact must still mount via player.startRiding on the server");
        assertTrue(vehicle.contains("field_184245_j") && vehicle.contains("clearRideCooldown(passenger);"),
                "removePassenger must clear vanilla's 60-tick rideCooldown after dismount");
        int remove = vehicle.indexOf("protected void removePassenger(Entity passenger)");
        int superCall = vehicle.indexOf("super.removePassenger(passenger);", remove);
        int clearCall = vehicle.indexOf("clearRideCooldown(passenger);", superCall);
        assertTrue(remove >= 0 && superCall > remove && clearCall > superCall,
                "rideCooldown must be cleared right after super.removePassenger sets it");

        String smoke = source("SmokeTest.java");
        assertTrue(smoke.contains("full-health iron-ingot mount probe"),
                "runtime smoke must verify a held iron ingot mounts a healthy plane");
        assertTrue(smoke.contains("processInitialInteract(pilot, EnumHand.MAIN_HAND)"),
                "runtime smoke must verify bare-hand right-click re-sits after a real dismount");
    }
}
