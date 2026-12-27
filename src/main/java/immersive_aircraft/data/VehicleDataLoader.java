package immersive_aircraft.data;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import immersive_aircraft.entity.misc.VehicleData;
import net.minecraft.util.ResourceLocation;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;

/**
 * 1.12.2 port of upstream VehicleDataLoader: loads /data/immersive_aircraft/aircraft/&lt;path&gt;.json
 * from the classpath via Gson, cached by ResourceLocation. get() returns an empty
 * VehicleData when the file is missing (matching upstream EMPTY fallback).
 */
public class VehicleDataLoader {
    private static final Logger LOGGER = LogManager.getLogger();

    public static final Map<ResourceLocation, VehicleData> REGISTRY = new HashMap<>();
    public static final Map<ResourceLocation, VehicleData> CLIENT_REGISTRY = new HashMap<>();

    private static final VehicleData EMPTY = new VehicleData();

    public static VehicleData get(ResourceLocation identifier) {
        if (identifier == null) return EMPTY;
        VehicleData cached = CLIENT_REGISTRY.get(identifier);
        if (cached == null) {
            cached = REGISTRY.get(identifier);
        }
        if (cached != null) return cached;

        String path = "/data/" + identifier.getNamespace() + "/aircraft/" + identifier.getPath() + ".json";
        try (InputStream stream = VehicleDataLoader.class.getResourceAsStream(path)) {
            if (stream == null) {
                LOGGER.warn("Aircraft data file not found: {}", path);
                return EMPTY;
            }
            JsonObject json = new JsonParser().parse(new InputStreamReader(stream, StandardCharsets.UTF_8)).getAsJsonObject();
            VehicleData data = new VehicleData(json);
            REGISTRY.put(identifier, data);
            CLIENT_REGISTRY.put(identifier, data);
            return data;
        } catch (Exception e) {
            LOGGER.error("Parsing error on aircraft {}: {}", identifier, e.getMessage());
            return EMPTY;
        }
    }

    public static void reload() {
        REGISTRY.clear();
        CLIENT_REGISTRY.clear();
    }
}
