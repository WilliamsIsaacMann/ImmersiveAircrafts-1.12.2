package immersive_aircraft;

import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.Vec3d;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/**
 * Common constants and platform hooks, ported to Minecraft 1.12.2 Forge.
 * The mXparser non-commercial license confirmation is intentionally absent:
 * 1.12.2 animation expressions are evaluated by the BBModel animation runtime.
 */
public final class Main {
    public static final String MOD_ID = "immersive_aircraft";
    public static String MOD_LOADER = "forge";
    public static final Logger LOGGER = LogManager.getLogger(MOD_ID);

    public static CameraGetter cameraGetter = () -> Vec3d.ZERO;
    public static FirstPersonGetter firstPersonGetter = () -> false;
    public static DebouncingGetter debouncingGetter = key -> false;

    public static float frameTime = 0.0f;

    private Main() {
    }

    public static ResourceLocation locate(String path) {
        return new ResourceLocation(MOD_ID, path);
    }

    public interface CameraGetter {
        Vec3d getPosition();
    }

    public interface FirstPersonGetter {
        boolean isFirstPerson();
    }

    public enum Key {
        BOOST,
        DISMOUNT
    }

    public interface DebouncingGetter {
        boolean is(Key keybinding);
    }
}
