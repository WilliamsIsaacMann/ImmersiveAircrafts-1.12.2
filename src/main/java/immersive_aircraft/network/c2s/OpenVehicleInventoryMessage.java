package immersive_aircraft.network.c2s;

import immersive_aircraft.cobalt.network.Message;
import immersive_aircraft.entity.InventoryVehicleEntity;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.network.PacketBuffer;

/**
 * Client -> server request to open the ridden vehicle's inventory.
 *
 * <p>Upstream equivalent: ClientPlayerInteractionManagerMixin.isServerControlledInventory()
 * makes the vanilla inventory key open the ridden InventoryVehicleEntity's container instead
 * of the player inventory. 1.12.2 has no equivalent hook point, so the client cancels the
 * GuiInventory open event while riding (ClientMain.ClientEvents.onGuiOpen) and sends this
 * message; the server opens the vehicle container via InventoryVehicleEntity.openInventory,
 * which sends the vanilla SPacketOpenWindow and the normal mod GUI handler opens GuiVehicle.</p>
 */
public class OpenVehicleInventoryMessage implements Message {
    public OpenVehicleInventoryMessage() {
    }

    @Override
    public void encode(PacketBuffer buf) {
    }

    @Override
    public void decode(PacketBuffer buf) {
    }

    @Override
    public void receiveServer(EntityPlayerMP player) {
        if (player == null) {
            return;
        }
        Entity vehicle = player.getRidingEntity();
        if (vehicle instanceof InventoryVehicleEntity) {
            ((InventoryVehicleEntity) vehicle).openInventory(player);
        }
    }
}
