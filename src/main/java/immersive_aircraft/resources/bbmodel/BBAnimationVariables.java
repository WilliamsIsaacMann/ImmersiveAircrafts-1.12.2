package immersive_aircraft.resources.bbmodel;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

/**
 * 1.12.2 port of upstream BBAnimationVariables without mXparser.
 * Variable values live in a plain Map&lt;String, Float&gt;; BBKeyframe evaluates
 * expressions against a snapshot of this map on every sample.
 */
public class BBAnimationVariables {
    public static final Map<String, Float> REGISTRY = new HashMap<>();

    public static void register(String name) {
        REGISTRY.putIfAbsent(name, 0.0f);
    }

    public static float get(String name) {
        Float value = REGISTRY.get(name);
        return value == null ? 0.0f : value;
    }

    public static void set(String name, float value) {
        REGISTRY.put(name, value);
    }

    public static Map<String, Float> snapshot() {
        return Collections.unmodifiableMap(new HashMap<>(REGISTRY));
    }

    static {
        register("time");
        register("engine_rotation");
        register("pressing_interpolated_x");
        register("pressing_interpolated_y");
        register("pressing_interpolated_z");
        register("yaw");
        register("pitch");
        register("roll");
        register("velocity_x");
        register("velocity_y");
        register("velocity_z");
        register("turret_yaw");
        register("turret_pitch");
        register("turret_roll");
        register("turret_cooldown");
        register("balloon_pitch");
        register("balloon_roll");
        register("chest");
    }
}
