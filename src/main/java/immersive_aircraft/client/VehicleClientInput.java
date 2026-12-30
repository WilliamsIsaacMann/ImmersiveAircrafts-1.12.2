package immersive_aircraft.client;

import immersive_aircraft.entity.VehicleEntity;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

/**
 * Client-only input bridge for common vehicle entities.
 *
 * <p>Forge 1.12.2's SideTransformer rejects {@code net.minecraft.client.settings.KeyBinding}
 * on a dedicated server. If a common entity class's verification/constant pool referenced
 * {@link KeyBindings} or {@link AircraftKeyBinding} directly, entity registration via
 * {@code EntityRegistry.registerModEntity} (which calls getDeclaredConstructor) would fail
 * with {@code NoClassDefFoundError: net/minecraft/client/settings/KeyBinding}. All client
 * input types are therefore isolated behind this {@code @SideOnly(Side.CLIENT)} facade,
 * which is only invoked inside {@code world.isRemote && isUser()} branches.</p>
 */
@SideOnly(Side.CLIENT)
public final class VehicleClientInput {
    private VehicleClientInput() {
    }

    /** Applies local keyboard/mouse controls to the vehicle, matching upstream updateControls. */
    public static void applyControls(VehicleEntity vehicle) {
        boolean airplane = vehicle.useAirplaneControls();
        vehicle.setInputs(
                MouseFlight.yawInput(vehicle,
                        AircraftInput.axis(KeyBindings.left, KeyBindings.right)),
                AircraftInput.axis(
                        airplane ? KeyBindings.throttleUp : KeyBindings.up,
                        airplane ? KeyBindings.throttleDown : KeyBindings.down),
                MouseFlight.pitchInput(vehicle,
                        AircraftInput.axis(
                                airplane ? KeyBindings.push : KeyBindings.forward,
                                airplane ? KeyBindings.pull : KeyBindings.backward)));
    }

    public static boolean isMouseFlightEnabled(VehicleEntity vehicle) {
        return MouseFlight.isEnabled(vehicle);
    }

    public static boolean isMouseFlightPiloting(VehicleEntity vehicle) {
        return MouseFlight.isPiloting(vehicle);
    }

    public static float airplaneThrottle() {
        return AircraftInput.throttle();
    }

    public static float airplaneBrake() {
        return AircraftInput.strength(KeyBindings.throttleDown);
    }

    /** True while the "sit still + hold descend" onboard dismount hint should show (upstream tickPilot). */
    public static boolean shouldShowMountHint(VehicleEntity vehicle) {
        boolean airplane = vehicle.useAirplaneControls();
        return (airplane ? KeyBindings.throttleDown : KeyBindings.down).isDown();
    }

    /** Translated key name for the dismount key (upstream KeyBindings.dismount.getTranslatedKeyMessage()). */
    public static String getDismountKeyName() {
        return KeyBindings.dismount.getDisplayName();
    }
}
