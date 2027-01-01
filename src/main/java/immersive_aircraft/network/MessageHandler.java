package immersive_aircraft.network;

import immersive_aircraft.cobalt.network.NetworkHandler;
import immersive_aircraft.network.c2s.*;
import immersive_aircraft.network.s2c.*;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/**
 * 1.12.2 port of upstream network/MessageHandler.java: declares the shared
 * client-side message handler interface and the explicit packet id map used by
 * both sides of the connection.
 */
public interface MessageHandler {
    int PILOT_INPUT = 1;
    int COMMAND = 2;
    int ENGINE_POWER = 3;
    int COLLISION = 4;
    int FIRE = 5;
    int INVENTORY_REQUEST = 6;
    int SEAT_CHANGE = 7;
    int OPEN_GUI_REQUEST = 8;
    int INVENTORY_UPDATE = 9;
    int AIRCRAFT_DATA = 10;
    int FIRE_RESPONSE = 11;
    int VEHICLE_UPGRADES = 12;
    int OPEN_VEHICLE_INVENTORY = 13;
    int EXPLOSION_EFFECT = 14;

    Logger LOGGER = LogManager.getLogger();

    void handleOpenGuiRequest(OpenGuiRequest request);

    void handleInventoryUpdate(InventoryUpdateMessage message);

    void handleFire(FireResponse fireResponse);

    /** Registers every message id and class on both client and server. Idempotent. */
    static void registerMessages() {
        NetworkHandler.init();
        NetworkHandler.register(PILOT_INPUT, PilotInputMessage.class);
        NetworkHandler.register(COMMAND, CommandMessage.class);
        NetworkHandler.register(ENGINE_POWER, EnginePowerMessage.class);
        NetworkHandler.register(COLLISION, CollisionMessage.class);
        NetworkHandler.register(FIRE, FireMessage.class);
        NetworkHandler.register(INVENTORY_REQUEST, InventoryRequest.class);
        NetworkHandler.register(SEAT_CHANGE, SeatChangeMessage.class);
        NetworkHandler.register(OPEN_GUI_REQUEST, OpenGuiRequest.class);
        NetworkHandler.register(INVENTORY_UPDATE, InventoryUpdateMessage.class);
        NetworkHandler.register(AIRCRAFT_DATA, AircraftDataMessage.class);
        NetworkHandler.register(FIRE_RESPONSE, FireResponse.class);
        NetworkHandler.register(VEHICLE_UPGRADES, VehicleUpgradesMessage.class);
        NetworkHandler.register(OPEN_VEHICLE_INVENTORY, OpenVehicleInventoryMessage.class);
        NetworkHandler.register(EXPLOSION_EFFECT, ExplosionEffectMessage.class);
    }

    static void init() {
        registerMessages();
    }
}
