package immersive_aircraft.client;

import net.minecraft.client.settings.KeyBinding;

/**
 * 1.12.2 port of upstream ControllerInput.
 * Returns 0..1 for an active analog axis or -1 to fall back to the keyboard binding.
 */
@FunctionalInterface
public interface ControllerInput {
    float strength(KeyBinding key);
}
