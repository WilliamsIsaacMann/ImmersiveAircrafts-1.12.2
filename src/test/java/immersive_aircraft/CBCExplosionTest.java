package immersive_aircraft;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import immersive_aircraft.network.s2c.ExplosionEffectMessage;
import io.netty.buffer.Unpooled;
import net.minecraft.network.PacketBuffer;
import org.junit.jupiter.api.Test;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.security.MessageDigest;
import java.util.LinkedHashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Guards the round-35 Create Big Cannons shell explosion added to the 1.12.2 biplane crash:
 * verbatim CBC explosion smoke textures and shell sounds, canonical static SoundEvent
 * registration, packet round-trip, vehicle wiring, and the 1.12.2 smoke fix
 * (back-to-front sorted translucent puffs rendered with depthMask(false)).
 */
public class CBCExplosionTest {
    private static final String ASSETS = "/assets/immersive_aircraft/";

    /** sha256 of the 11 verbatim asset-reference/cbc/textures/particle/explosion_smokeN.png files. */
    private static final Map<Integer, String> EXPECTED_SMOKE_SHA256 = new LinkedHashMap<>();

    static {
        EXPECTED_SMOKE_SHA256.put(0, "540a34b7ad8f95be08064bd25edca86147cd7369c1cfbdead2b5a144f15a9ce8");
        EXPECTED_SMOKE_SHA256.put(1, "6651f3b2ac9643ac1941d2a5e532f26a1aaf4a7b0e1ca136096d8ae12e8b9ccb");
        EXPECTED_SMOKE_SHA256.put(2, "b77f30c935ddefd17018dcc1d7d1c3ea98926af53819e32bd42647e27f64d880");
        EXPECTED_SMOKE_SHA256.put(3, "d15a8e049af873dc81fe8a9b63ed0cc12922932b5179d46087c527b6981f32a7");
        EXPECTED_SMOKE_SHA256.put(4, "4806f71801139dc1c649d09eb255d8642c197349a4aa38ed0e488ec9222aba7e");
        EXPECTED_SMOKE_SHA256.put(5, "51360f9cf51657a857c644aafb75a850ee93831f755a29e3bb8e8b5dcb133d9f");
        EXPECTED_SMOKE_SHA256.put(6, "da9532d6cccf47d65e80afb03ca4f7d7dd832f4acbf881523c319fb8c26f0a3a");
        EXPECTED_SMOKE_SHA256.put(7, "4374a8cc06690cd64d9b30a1b4d0a4c96283fa29b9b7077309ac07df3ccbed3c");
        EXPECTED_SMOKE_SHA256.put(8, "d6add21f53fcb948a68317c5bed989179f0e152cf99c3cc184486361df2c06fe");
        EXPECTED_SMOKE_SHA256.put(9, "2646e028cb3c6abb5c7987bd7cf7dd889e9d9b2faf04388a7849bfc10b31b4a4");
        EXPECTED_SMOKE_SHA256.put(10, "fb9b3319d5f9265ec80e55ed6c91b6dcef1db429ae4c13037c6dc5830fe03ae3");
    }

    private static String source(String path) throws Exception {
        return new String(Files.readAllBytes(Paths.get(path)), StandardCharsets.UTF_8);
    }

    private static byte[] resource(String path) throws Exception {
        try (InputStream in = CBCExplosionTest.class.getResourceAsStream(path)) {
            assertNotNull(in, "missing resource: " + path);
            byte[] out = new byte[in.available() > 0 ? in.available() : 4096];
            int total = 0;
            int read;
            while ((read = in.read(out, total, out.length - total)) != -1) {
                total += read;
                if (total == out.length) {
                    byte[] bigger = new byte[out.length * 2];
                    System.arraycopy(out, 0, bigger, 0, total);
                    out = bigger;
                }
            }
            byte[] exact = new byte[total];
            System.arraycopy(out, 0, exact, 0, total);
            return exact;
        }
    }

    private static String sha256(byte[] data) throws Exception {
        MessageDigest md = MessageDigest.getInstance("SHA-256");
        byte[] hash = md.digest(data);
        StringBuilder sb = new StringBuilder(hash.length * 2);
        for (byte b : hash) {
            sb.append(String.format("%02x", b & 0xFF));
        }
        return sb.toString();
    }

    @Test
    public void allElevenCbcExplosionSmokeFramesMatchVerbatimSha256() throws Exception {
        for (Map.Entry<Integer, String> entry : EXPECTED_SMOKE_SHA256.entrySet()) {
            String path = ASSETS + "textures/particle/explosion_smoke_" + entry.getKey() + ".png";
            assertEquals(entry.getValue(), sha256(resource(path)),
                    "verbatim CBC explosion smoke frame " + entry.getKey());
        }
    }

    @Test
    public void allThreeCbcShellExplosionOggFilesExistOnClasspath() throws Exception {
        for (String name : new String[]{"shell_explosion", "shell_explosion_1", "shell_explosion_2"}) {
            byte[] ogg = resource(ASSETS + "sounds/" + name + ".ogg");
            assertTrue(ogg.length > 1000, "non-empty OGG for " + name);
            assertEquals((byte) 'O', ogg[0], "OggS magic for " + name);
            assertEquals((byte) 'g', ogg[1], "OggS magic for " + name);
        }
    }

    @Test
    public void soundsJsonAndSoundsRegistrationIncludeShellExplosions() throws Exception {
        JsonObject soundsJson;
        try (InputStream in = CBCExplosionTest.class.getResourceAsStream(ASSETS + "sounds.json")) {
            assertNotNull(in);
            soundsJson = new JsonParser().parse(new InputStreamReader(in, StandardCharsets.UTF_8))
                    .getAsJsonObject();
        }
        assertEquals(14, soundsJson.entrySet().size(), "sounds.json key count");
        for (String name : new String[]{"shell_explosion", "shell_explosion_1", "shell_explosion_2"}) {
            JsonObject entry = soundsJson.getAsJsonObject(name);
            assertNotNull(entry, "sounds.json key " + name);
            assertEquals("neutral", entry.get("category").getAsString(), "1.12.2 SoundCategory name");
            JsonArray list = entry.getAsJsonArray("sounds");
            assertEquals(1, list.size(), "one sound entry for " + name);
            JsonObject sound = list.get(0).getAsJsonObject();
            assertEquals("immersive_aircraft:" + name, sound.get("name").getAsString());
            assertEquals(64, sound.get("attenuation_distance").getAsInt(), "blast sound range");
        }
        String sounds = source("src/main/java/immersive_aircraft/Sounds.java");
        for (String field : new String[]{"SHELL_EXPLOSION", "SHELL_EXPLOSION_1", "SHELL_EXPLOSION_2"}) {
            assertTrue(sounds.contains("SoundEvent " + field + " = create("), "static final SoundEvent " + field);
            assertTrue(sounds.contains(field + ")") || sounds.contains(field + ","),
                    "Sounds.all() includes " + field);
        }
        assertFalse(sounds.contains("Supplier"), "no lazy SoundEvent suppliers on 1.12.2");
    }

    @Test
    public void explosionEffectMessageEncodesAndDecodesPacketBuffer() {
        ExplosionEffectMessage sent = new ExplosionEffectMessage(316.4d, 4.75d, 802.84d, 2.5f, -123456789);
        PacketBuffer buf = new PacketBuffer(Unpooled.buffer());
        sent.encode(buf);
        ExplosionEffectMessage received = new ExplosionEffectMessage();
        received.decode(buf);
        assertEquals(sent.x, received.x, 1e-6);
        assertEquals(sent.y, received.y, 1e-6);
        assertEquals(sent.z, received.z, 1e-6);
        assertEquals(sent.radius, received.radius, 1e-6f);
        assertEquals(sent.seed, received.seed);
        assertEquals(0, buf.readableBytes(), "packet fully consumed");
    }

    @Test
    public void vehicleExplosionBranchKeepsVanillaAndAddsCbcSoundAndPacket() throws Exception {
        String vehicle = source("src/main/java/immersive_aircraft/entity/VehicleEntity.java");
        assertTrue(vehicle.contains("world.newExplosion(this, ox, oy, oz, Config.getInstance().crashExplosionRadius"),
                "keep upstream vanilla explosion damage/destruction");
        assertTrue(vehicle.contains("world.playSound(null, ox, oy, oz, shellSound, SoundCategory.NEUTRAL"),
                "play CBC shell explosion sound on server");
        assertTrue(vehicle.contains("Sounds.SHELL_EXPLOSION_1") && vehicle.contains("Sounds.SHELL_EXPLOSION_2"),
                "all three CBC shell explosion sounds selected");
        assertTrue(vehicle.contains("NetworkHandler.sendToAll(new ExplosionEffectMessage(ox, oy, oz"),
                "broadcast CBC explosion effect packet to clients");
        assertFalse(vehicle.contains("CBCExplosion"), "no client-only particle class in common entity bytecode");
    }

    @Test
    public void packetIdAndClientDispatchCallCbcExplosionClient() throws Exception {
        String handler = source("src/main/java/immersive_aircraft/network/MessageHandler.java");
        assertTrue(handler.contains("int EXPLOSION_EFFECT = 14;"), "packet id 14");
        assertTrue(handler.contains("NetworkHandler.register(EXPLOSION_EFFECT, ExplosionEffectMessage.class)"),
                "register explosion effect message");
        String client = source("src/main/java/immersive_aircraft/network/ClientMessageHandler.java");
        assertTrue(client.contains("instanceof ExplosionEffectMessage"), "dispatch branch");
        assertTrue(client.contains("CBCExplosionClient.spawn("), "client dispatch calls CBCExplosionClient.spawn");
        String main = source("src/main/java/immersive_aircraft/ClientMain.java");
        assertTrue(main.contains("CBCExplosionClient.install();"), "install client hooks in postLoad");
    }

    @Test
    public void explosionParticleManagerAppliesSmokeFix() throws Exception {
        String manager = source("src/main/java/immersive_aircraft/client/particle/CBCExplosionParticleManager.java");
        assertTrue(manager.contains("GlStateManager.depthMask(false)"), "smoke fix: no depth writes");
        assertTrue(manager.contains("smoke.sort(backToFront)"), "sort puffs back-to-front");
        assertTrue(manager.contains("GlStateManager.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA)"),
                "alpha blending");
        assertTrue(manager.contains("GlStateManager.alphaFunc(516, 0.003921569F)"), "vanilla particle alpha func");
        assertTrue(manager.contains("DefaultVertexFormats.PARTICLE_POSITION_TEX_COLOR_LMAP"), "particle vertex format");
        assertTrue(manager.contains("TextureMap.LOCATION_BLOCKS_TEXTURE"), "FX layer 1 block atlas");
        assertTrue(manager.contains("GlStateManager.depthMask(true)"), "restore vanilla depth mask");
        assertFalse(manager.contains("glGetFloat"), "avoid LWJGL2 direct-buffer queries");
    }

    @Test
    public void explosionSmokeParticleSetsParticleScaleAndNoPythonFormatSpecs() throws Exception {
        String particle = source("src/main/java/immersive_aircraft/client/particle/CBCExplosionSmokeParticle.java");
        assertTrue(particle.contains("particleScale ="), "visual size is particleScale");
        assertFalse(particle.contains("setSize("), "setSize only sets collision bounds, not visual scale");
        assertTrue(particle.contains("canCollide = false"), "no collision");
        assertTrue(particle.contains("return 240 | (240 << 16);"), "full-bright readable at night");
        String client = source("src/main/java/immersive_aircraft/client/particle/CBCExplosionClient.java");
        assertTrue(client.contains("FRAME_COUNT = 11"), "all 11 CBC frames");
        assertTrue(client.contains("EnumParticleTypes.FLAME") && client.contains("EnumParticleTypes.EXPLOSION_NORMAL"),
                "blast sparks");
        assertFalse(client.contains("{:."), "log4j uses {} placeholders, not Python format specs");
        assertFalse(particle.contains("{:."), "no Python format specs");
        assertFalse(source("src/main/java/immersive_aircraft/client/particle/CBCExplosionParticleManager.java")
                .contains("{:."), "no Python format specs");
    }
}
