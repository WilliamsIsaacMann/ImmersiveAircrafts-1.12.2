package immersive_aircraft.client;

import immersive_aircraft.Main;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import net.minecraft.client.Minecraft;
import net.minecraft.client.settings.GameSettings;
import net.minecraft.client.settings.KeyBinding;
import org.lwjgl.input.Keyboard;

import java.util.ArrayList;
import java.util.List;

/**
 * 1.12.2 port of upstream KeyBindings.java. Default codes follow
 * upstream KeyBindings.java (translated from GLFW to LWJGL2), and the
 * vanilla-key fallback semantics of FallbackKeyMapping are preserved.
 */
@SideOnly(Side.CLIENT)
public class KeyBindings {
    private static final String CATEGORY = "itemGroup.immersive_aircraft.immersive_aircraft_tab";

    public static final List<KeyBinding> list = new ArrayList<>();

    public static final AircraftKeyBinding left, right, forward, backward, up, down;
    public static final AircraftKeyBinding throttleUp, throttleDown, pull, push;
    public static final AircraftKeyBinding dismount, boost, use, mouseControl, freeLook;

    static {
        GameSettings options = Minecraft.getMinecraft().gameSettings;

        left = newControlKey("control_left", Keyboard.KEY_A, options.keyBindLeft);
        right = newControlKey("control_right", Keyboard.KEY_D, options.keyBindRight);
        forward = newControlKey("control_forward", Keyboard.KEY_W, options.keyBindForward);
        backward = newControlKey("control_backward", Keyboard.KEY_S, options.keyBindBack);
        up = newControlKey("control_up", Keyboard.KEY_SPACE, options.keyBindJump);
        down = newControlKey("control_down", Keyboard.KEY_LSHIFT, options.keyBindSneak);
        throttleUp = newControlKey("control_throttle_up", Keyboard.KEY_SPACE, options.keyBindJump);
        throttleDown = newControlKey("control_throttle_down", Keyboard.KEY_LSHIFT, options.keyBindSneak);
        pull = newControlKey("control_pull", Keyboard.KEY_S, options.keyBindBack);
        push = newControlKey("control_push", Keyboard.KEY_W, options.keyBindForward);
        use = newControlKey("use", -99, options.keyBindUseItem);

        dismount = newKey("dismount", Keyboard.KEY_R);
        boost = newKey("boost", Keyboard.KEY_B);
        mouseControl = newKey("mouse_control", Keyboard.KEY_GRAVE);
        freeLook = newKey("free_look", Keyboard.KEY_LMENU);
    }

    private static AircraftKeyBinding newControlKey(String name, int defaultKey, KeyBinding fallback) {
        KeyBinding resolvedFallback = fallback != null ? fallback : Minecraft.getMinecraft().gameSettings.keyBindJump;
        return register("key.immersive_aircraft.fallback_" + name, defaultKey, resolvedFallback);
    }

    private static AircraftKeyBinding newKey(String name, int code) {
        return register("key.immersive_aircraft." + name, code, null);
    }

    private static AircraftKeyBinding register(String description, int code, KeyBinding fallback) {
        AircraftKeyBinding key = new AircraftKeyBinding(description, code, CATEGORY, fallback);
        list.add(key);
        return key;
    }

    /** Polls every registered binding once per client tick for press edges. */
    public static void update() {
        for (KeyBinding binding : list) {
            if (binding instanceof AircraftKeyBinding) {
                ((AircraftKeyBinding) binding).update();
            }
        }
    }

    /** Clears latched edges (used when the player leaves a vehicle or opens a GUI). */
    public static void clearClicks() {
        for (KeyBinding binding : list) {
            if (binding instanceof AircraftKeyBinding) {
                ((AircraftKeyBinding) binding).clear();
            }
        }
        consumeClick(boost);
        consumeClick(dismount);
        consumeClick(mouseControl);
    }

    public static KeyBinding getFallbackKey(KeyBinding key) {
        return key instanceof AircraftKeyBinding ? ((AircraftKeyBinding) key).getFallback() : null;
    }

    public static boolean isPhysicalDown(KeyBinding key) {
        if (key instanceof AircraftKeyBinding) {
            AircraftKeyBinding aircraftBinding = (AircraftKeyBinding) key;
            return aircraftBinding.isPhysicalDown() || aircraftBinding.isFallbackPhysicalDown();
        }
        return AircraftKeyBinding.isRawDown(key.getKeyCode());
    }

    public static boolean consumeClick(KeyBinding key) {
        if (key instanceof AircraftKeyBinding) {
            return ((AircraftKeyBinding) key).consumeClick();
        }
        return AircraftKeyBinding.drainClick(key);
    }

    /** Upstream KeyBindings.axis(positive, negative). */
    public static float axis(KeyBinding positive, KeyBinding negative) {
        return AircraftInput.strength(positive) - AircraftInput.strength(negative);
    }

    /** Vanilla key state of an arbitrary key binding, used by camera/control checks. */
    public static boolean isVanillaKeyDown(KeyBinding binding) {
        return GameSettings.isKeyDown(binding);
    }

    /** One-shot press state used by Main.debouncingGetter. */
    public static boolean debounce(Main.Key key) {
        if (key == Main.Key.BOOST) {
            return consumeClick(boost);
        } else if (key == Main.Key.DISMOUNT) {
            return consumeClick(dismount);
        }
        return false;
    }
}
