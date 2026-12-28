package immersive_aircraft.client;

import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import net.minecraft.client.Minecraft;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.util.math.MathHelper;

/**
 * 1.12.2 port of upstream AircraftInput.java (without third-party controller mods).
 *
 * <p>On 1.12.2 there is no analog controller backend, so {@link #throttle()}
 * always returns -1 (the "no analog throttle" sentinel) exactly as upstream
 * does when no controller triggered is pressed; the keyboard ramp in
 * AirplaneEntity.updateController then drives the throttle from movementY.</p>
 */
@SideOnly(Side.CLIENT)
public final class AircraftInput {
    private static ControllerInput controller = key -> -1;
    private static boolean initialized;

    private AircraftInput() {
    }

    public static void registerDefaults() {
        // No modded controller APIs are present in the 1.12.2 port.
    }

    public static void init() {
        if (initialized) {
            return;
        }
        Minecraft client = Minecraft.getMinecraft();
        if (client.world == null && client.player == null) {
            return;
        }
        initialized = true;
    }

    public static void setController(ControllerInput input) {
        controller = input != null ? input : key -> -1;
    }

    public static ControllerInput getController() {
        return controller;
    }

    public static float axis(KeyBinding positive, KeyBinding negative) {
        return strength(positive) - strength(negative);
    }

    /** Upstream AircraftInput.throttle(); -1 disables analog throttle. */
    public static float throttle() {
        Minecraft client = Minecraft.getMinecraft();
        if (client.currentScreen != null || !client.inGameHasFocus
            || KeyBindings.isPhysicalDown(KeyBindings.throttleUp)
            || KeyBindings.isPhysicalDown(KeyBindings.throttleDown)) {
            return -1;
        }
        float value = controller.strength(KeyBindings.throttleUp);
        return Float.isFinite(value) && value >= 0 ? MathHelper.clamp(value, 0.0f, 1.0f) : -1;
    }

    /** Upstream AircraftInput.strength(); 0..1 for a held key, 0 when unfocused. */
    public static float strength(KeyBinding key) {
        Minecraft client = Minecraft.getMinecraft();
        if (key == null || client.currentScreen != null || !client.inGameHasFocus) {
            return 0;
        }
        float value = controller.strength(key);
        KeyBinding fallback = KeyBindings.getFallbackKey(key);
        if (value < 0 && fallback != null) {
            value = controller.strength(fallback);
        }
        if (!Float.isFinite(value) || value < 0) {
            return KeyBindings.isPhysicalDown(key) ? 1 : 0;
        }
        return KeyBindings.isPhysicalDown(key) ? 1 : MathHelper.clamp(value, 0.0f, 1.0f);
    }
}
