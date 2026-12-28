package immersive_aircraft.client;

import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import net.minecraft.client.settings.KeyBinding;
import net.minecraftforge.client.settings.KeyConflictContext;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;

/**
 * A 1.12.2 KeyBinding with upstream FallbackKeyMapping semantics plus edge
 * detection for one-shot ("consumeClick") presses.
 *
 * <p>Physical key state is read directly from LWJGL instead of relying on
 * KeyBinding.onTick / Forge's KeyBindingMap, because several aircraft bindings
 * intentionally share vanilla keys (WASD/Space/Shift/right click) and Forge's
 * map would only deliver key events to one binding per key code.</p>
 */
@SideOnly(Side.CLIENT)
public class AircraftKeyBinding extends KeyBinding {
    private final KeyBinding fallback;
    private boolean lastDown;
    private boolean clicked;

    public AircraftKeyBinding(String description, int defaultKeyCode, String category, KeyBinding fallback) {
        super(description, defaultKeyCode, category);
        this.fallback = fallback;
        setKeyConflictContext(KeyConflictContext.IN_GAME);
    }

    public KeyBinding getFallback() {
        return isSetToDefaultValue() ? fallback : null;
    }

    public boolean isPhysicalDown() {
        return isRawDown(getKeyCode());
    }

    public boolean isFallbackPhysicalDown() {
        KeyBinding f = getFallback();
        return f != null && isRawDown(f.getKeyCode());
    }

    @Override
    public boolean isKeyDown() {
        return isDown();
    }

    /** Held state of this binding (own key or untouched vanilla fallback key). */
    public boolean isDown() {
        return isPhysicalDown() || isFallbackPhysicalDown();
    }

    /** Polls once per client tick to latch key-press edges. */
    public void update() {
        boolean now = isDown();
        if (now && !lastDown) {
            clicked = true;
        }
        lastDown = now;
    }

    /** Drains all pending press edges, matching modern KeyMapping.consumeClick(). */
    public boolean consumeClick() {
        boolean result = clicked;
        clicked = false;
        return result;
    }

    public void clear() {
        lastDown = false;
        clicked = false;
    }

    /** 1.12.2 key codes: 0 = unbound, 1..255 = Keyboard, -100..-99... = Mouse button + 100. */
    public static boolean isRawDown(int keyCode) {
        if (keyCode == 0) {
            return false;
        }
        if (keyCode < 0) {
            int button = keyCode + 100;
            return button >= 0 && button < 16 && Mouse.isButtonDown(button);
        }
        if (keyCode <= 255) {
            return Keyboard.isKeyDown(keyCode);
        }
        return false;
    }

    public static boolean drainClick(KeyBinding vanillaBinding) {
        if (vanillaBinding instanceof AircraftKeyBinding) {
            return ((AircraftKeyBinding) vanillaBinding).consumeClick();
        }
        return vanillaBinding != null && vanillaBinding.isKeyDown();
    }
}
