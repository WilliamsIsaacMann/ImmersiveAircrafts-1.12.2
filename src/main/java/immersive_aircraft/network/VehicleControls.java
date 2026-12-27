package immersive_aircraft.network;

import immersive_aircraft.entity.VehicleEntity;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.lang.reflect.Field;
import java.lang.reflect.Method;

/**
 * Bridges EnginePowerMessage to WP2's engine target API whether it is exposed
 * as VehicleEntity#setEngineTarget(float) (upstream EngineVehicle) or as an
 * engineTarget field on the entity.
 */
public final class VehicleControls {
    private static final Logger LOGGER = LogManager.getLogger();
    private static Method SET_METHOD;
    private static Field TARGET_FIELD;
    private static boolean probed;

    private VehicleControls() {
    }

    private static synchronized void probe() {
        if (probed) return;
        probed = true;
        try {
            SET_METHOD = VehicleEntity.class.getMethod("setEngineTarget", float.class);
        } catch (Exception e) {
            LOGGER.debug("[immersive_aircraft] setEngineTarget method not present; trying engineTarget field");
        }
        if (SET_METHOD == null) {
            try {
                TARGET_FIELD = VehicleEntity.class.getDeclaredField("engineTarget");
                TARGET_FIELD.setAccessible(true);
            } catch (Exception e) {
                LOGGER.debug("[immersive_aircraft] engineTarget field not present on VehicleEntity");
            }
        }
    }

    public static void setEngineTarget(VehicleEntity vehicle, float target) {
        probe();
        try {
            if (SET_METHOD != null) {
                SET_METHOD.invoke(vehicle, target);
            } else if (TARGET_FIELD != null) {
                TARGET_FIELD.setFloat(vehicle, target);
            }
        } catch (Exception e) {
            LOGGER.warn("[immersive_aircraft] Could not apply engine target " + target, e);
        }
    }
}
