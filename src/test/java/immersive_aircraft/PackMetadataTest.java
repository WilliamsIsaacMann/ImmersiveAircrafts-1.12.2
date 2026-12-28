package immersive_aircraft;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Guards against the 1.12.2 client crash
 * {@code com.google.gson.JsonParseException: Invalid/missing description!} thrown by
 * {@code PackMetadataSectionSerializer} when {@code pack.mcmeta} lacks the exact
 * {@code pack.description} string field (e.g. typo {@code pack_description}).
 */
public class PackMetadataTest {
    @Test
    public void packMetadataHasValidDescription() throws Exception {
        try (InputStream in = getClass().getResourceAsStream("/pack.mcmeta")) {
            assertNotNull(in, "pack.mcmeta must be packaged in the jar");
            JsonObject root = new JsonParser().parse(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
            JsonObject pack = root.getAsJsonObject("pack");
            assertNotNull(pack, "pack.mcmeta must contain a 'pack' object");
            assertTrue(pack.has("description") && pack.get("description").isJsonPrimitive()
                            && pack.get("description").getAsJsonPrimitive().isString()
                            && !pack.get("description").getAsString().trim().isEmpty(),
                    "pack.description must be a non-empty string (1.12.2 PackMetadataSectionSerializer)");
            assertEquals(3, pack.get("pack_format").getAsInt(), "1.12.2 uses pack_format 3");
        }
    }
}
