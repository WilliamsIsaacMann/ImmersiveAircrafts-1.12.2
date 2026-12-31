package immersive_aircraft;

import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;

import static org.junit.jupiter.api.Assertions.*;

/** Guards 1.12.2 lightmap axis order and entity tracking-range units. */
public class Round30ParityTest {
    private static String readSource(String relative) throws Exception {
        return new String(Files.readAllBytes(
                Paths.get("src/main/java/" + relative)), StandardCharsets.UTF_8);
    }

    @Test
    public void lightmapVertexCoordsUseSkyThenBlockLikeVanilla() throws Exception {
        String renderer = readSource("immersive_aircraft/client/render/entity/renderer/utils/BBModelRenderer.java");
        String trail = readSource("immersive_aircraft/client/render/entity/renderer/TrailRenderer.java");
        // 1.12.2 BufferBuilder.lightmap(sky, block) writes block as U and sky as V
        // into TEX_2S; passing (block, sky) swaps the axes and makes the plane
        // full-bright at night whenever any block/sky light is present.
        assertTrue(renderer.contains(".lightmap(lightV, lightU)"));
        assertTrue(renderer.contains(".lightmap(light >>> 16, light & 0xFFFF)"));
        assertFalse(renderer.contains(".lightmap(lightU, lightV)"));
        assertFalse(renderer.contains(".lightmap(light & 0xFFFF, light >>> 16)"));
        assertTrue(trail.contains(".lightmap(light >>> 16, light & 0xFFFF)"));
        assertTrue(renderer.contains("entity.world.getCombinedLight("),
                "Light must come from surrounding world light, never fixed FULL_LIGHT");
        assertTrue(renderer.contains("(sky << 20) | (block << 4)"),
                "Use World.getCombinedLight packing");
    }

    @Test
    public void biplaneTrackingRangeMatchesUpstreamTwelveChunksInBlocks() throws Exception {
        String entities = readSource("immersive_aircraft/Entities.java");
        assertTrue(entities.contains("BIPLANE_TRACKING_RANGE = 12 * 16"),
                "1.12.2 trackingRange is in blocks; upstream clientTrackingRange(12) is chunks");
        assertTrue(entities.contains("BIPLANE_TRACKING_RANGE, BIPLANE_UPDATE_INTERVAL"));
    }
}
