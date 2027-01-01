package immersive_aircraft.network;

import immersive_aircraft.client.gui.GuiVehicle;
import immersive_aircraft.client.particle.CBCExplosionClient;
import immersive_aircraft.cobalt.network.Message;
import immersive_aircraft.entity.InventoryVehicleEntity;
import immersive_aircraft.network.s2c.ExplosionEffectMessage;
import immersive_aircraft.network.s2c.FireResponse;
import immersive_aircraft.network.s2c.InventoryUpdateMessage;
import immersive_aircraft.network.s2c.OpenGuiRequest;
import immersive_aircraft.screen.VehicleScreenHandler;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.WorldClient;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.EnumParticleTypes;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/**
 * 1.12.2 port of upstream network/ClientMessageHandler.java.
 * Dispatches s2c messages onto the client main thread and opens the vehicle
 * GUI with the VehicleScreenHandler built in this package.
 */
public class ClientMessageHandler implements MessageHandler {
    public static final ClientMessageHandler INSTANCE = new ClientMessageHandler();
    private static final Logger LOGGER = LogManager.getLogger();

    public static void init() {
        MessageHandler.registerMessages();
        // Mirror upstream Main.messageHandler if WP2 declared that field.
        try {
            java.lang.reflect.Field field = Class.forName("immersive_aircraft.Main").getField("messageHandler");
            field.set(null, INSTANCE);
        } catch (Exception e) {
            LOGGER.debug("[immersive_aircraft] Main.messageHandler field absent (optional): {}", e.getMessage());
        }
    }

    /** Called from MainNetworkMessage after the client main-thread task runs. */
    public static void dispatch(Message message) {
        init();
        if (message instanceof OpenGuiRequest) {
            INSTANCE.handleOpenGuiRequest((OpenGuiRequest) message);
        } else if (message instanceof InventoryUpdateMessage) {
            INSTANCE.handleInventoryUpdate((InventoryUpdateMessage) message);
        } else if (message instanceof FireResponse) {
            INSTANCE.handleFire((FireResponse) message);
        } else if (message instanceof ExplosionEffectMessage) {
            ExplosionEffectMessage explosion = (ExplosionEffectMessage) message;
            WorldClient world = Minecraft.getMinecraft().world;
            if (world != null && world.isRemote) {
                CBCExplosionClient.spawn(world, explosion.x, explosion.y, explosion.z,
                        explosion.radius, explosion.seed);
            }
        } else {
            message.receiveClient();
        }
    }

    @Override
    public void handleOpenGuiRequest(OpenGuiRequest message) {
        Minecraft client = Minecraft.getMinecraft();
        WorldClient world = client.world;
        EntityPlayer player = client.player;
        if (world == null || player == null) {
            return;
        }
        net.minecraft.entity.Entity entity = world.getEntityByID(message.getVehicle());
        if (!(entity instanceof InventoryVehicleEntity)) {
            return;
        }
        InventoryVehicleEntity vehicle = (InventoryVehicleEntity) entity;
        VehicleScreenHandler handler = new VehicleScreenHandler(player, vehicle);
        handler.windowId = message.getSyncId();
        player.openContainer = handler;
        client.displayGuiScreen(new GuiVehicle(handler, player.inventory));
    }

    @Override
    public void handleInventoryUpdate(InventoryUpdateMessage message) {
        Minecraft client = Minecraft.getMinecraft();
        if (client.world == null || client.player == null) {
            return;
        }
        net.minecraft.entity.Entity entity = client.world.getEntityByID(message.getVehicle());
        if (entity instanceof InventoryVehicleEntity) {
            InventoryVehicleEntity vehicle = (InventoryVehicleEntity) entity;
            if (message.isFullInventory()) {
                message.applyFullInventory(vehicle);
            } else {
                vehicle.getInventory().setInventorySlotContents(message.getIndex(), message.getStack(vehicle));
            }
        }
    }

    @Override
    public void handleFire(FireResponse fireResponse) {
        WorldClient level = Minecraft.getMinecraft().world;
        if (level == null) {
            return;
        }
        double r = 0.1;
        java.util.Random random = level.rand;
        for (int t = 0; t < 2; ++t) {
            for (int i = 0; i < 5; ++i) {
                level.spawnParticle(t == 0 ? EnumParticleTypes.FLAME : EnumParticleTypes.SMOKE_NORMAL,
                        fireResponse.x, fireResponse.y, fireResponse.z,
                        fireResponse.vx + (random.nextDouble() - 0.5) * r,
                        fireResponse.vy + (random.nextDouble() - 0.5) * r,
                        fireResponse.vz + (random.nextDouble() - 0.5) * r);
            }
        }
    }
}
