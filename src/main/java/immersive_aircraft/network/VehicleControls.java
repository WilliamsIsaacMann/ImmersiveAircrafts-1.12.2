package immersive_aircraft.network;

import immersive_aircraft.entity.VehicleEntity;
import immersive_aircraft.entity.EngineVehicle;

/**
 * 1.12.2 equivalent of upstream EnginePowerMessage's direct
 * {@code EngineVehicle#setEngineTarget(float)} call. The method lives on
 * EngineVehicle (not VehicleEntity), which is why the old reflective lookup on
 * VehicleEntity always failed and the server engine target stayed 0.
 */
public final class VehicleControls {
    private VehicleControls() {
    }

    public static void setEngineTarget(VehicleEntity vehicle, float target) {
        if (vehicle instanceof EngineVehicle) {
            ((EngineVehicle) vehicle).setEngineTarget(target);
        }
    }
}
