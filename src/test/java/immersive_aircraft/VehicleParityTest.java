package immersive_aircraft;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import immersive_aircraft.entity.misc.PassengerSeat;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Regression guards for the round-21 gameplay fixes reported by the user:
 * wrong sitting height/posture, controls &amp; engine desync (reflection),
 * plane not flying / too slow (server-authoritative physics), camera pitch,
 * day-time vs total-time clocks, and broken 1.12.2 item/entity/tab names.
 */
public class VehicleParityTest {
    private static final String ROOT = "src/main/java/immersive_aircraft/";

    private static String source(String relativePath) throws IOException {
        Path path = Paths.get(ROOT + relativePath);
        assertTrue(Files.exists(path), "missing source file: " + path);
        return new String(Files.readAllBytes(path), StandardCharsets.UTF_8);
    }

    /** Removes // and /* ... *\/ comments so assertions only inspect executable code. */
    private static String stripComments(String source) {
        String noBlock = source.replaceAll("(?s)/\\*.*?\\*/", "");
        return noBlock.replaceAll("(?m)//.*$", "");
    }

    private static String methodBody(String source, String signature) {
        int start = source.indexOf(signature);
        assertTrue(start >= 0, "method not found: " + signature);
        int open = source.indexOf('{', start);
        int depth = 0;
        for (int i = open; i < source.length(); i++) {
            char c = source.charAt(i);
            if (c == '{') depth++;
            else if (c == '}') {
                depth--;
                if (depth == 0) return source.substring(open + 1, i);
            }
        }
        fail("unbalanced braces for " + signature);
        return "";
    }

    private static String lang() throws IOException {
        Path path = Paths.get("src/main/resources/assets/immersive_aircraft/lang/en_us.lang");
        return new String(Files.readAllBytes(path), StandardCharsets.UTF_8);
    }

    private static boolean hasLangKey(String lang, String key) {
        return Pattern.compile("(?m)^" + Pattern.quote(key) + "=").matcher(lang).find();
    }

    // ------------------------------------------------------------------ seat

    @Test
    public void passengerSeatMatchesUpstreamAttachmentPoint() {
        assertEquals(0.6f, PassengerSeat.PLAYER_VEHICLE_ATTACHMENT_Y, 0.0f);
        assertEquals(0.6f, PassengerSeat.attachmentY(true), 0.0f);
        assertEquals(0.0f, PassengerSeat.attachmentY(false), 0.0f);
        // Biplane seat is (0, 0.375, -0.6); upstream subtracts getVehicleAttachmentPoint (0, 0.6, 0).
        assertEquals(-0.225f, PassengerSeat.localY(0.375f, true), 1.0e-6f);
        // Non-player passengers have no attachment offset.
        assertEquals(0.375f, PassengerSeat.localY(0.375f, false), 1.0e-6f);
        // Regression: the old port seated the player at +0.6875 (0.9125 blocks too high).
        assertNotEquals(0.6875f, PassengerSeat.localY(0.375f, true), 0.1f);
    }

    @Test
    public void updatePassengerUsesAttachmentPointAndNotVanillaOffsets() throws Exception {
        String body = stripComments(
                methodBody(source("entity/VehicleEntity.java"), "public void updatePassenger(Entity passenger)"));
        assertTrue(body.contains("PassengerSeat.localY(py, passenger instanceof EntityPlayer)"),
                "updatePassenger must seat players via PassengerSeat.localY");
        assertFalse(body.contains("getMountedYOffset"), "must not mix in 1.12.2 getMountedYOffset");
        assertFalse(body.contains("getYOffset"), "must not mix in 1.12.2 getYOffset");
    }

    // ------------------------------------------------------- control / physics

    @Test
    public void isControlledByLocalInstanceMatchesUpstreamClientAuthority() throws Exception {
        String body = methodBody(source("entity/VehicleEntity.java"),
                "public boolean isControlledByLocalInstance()");
        assertTrue(body.replaceAll("\\s+", " ").contains(
                        "return world.isRemote && ((EntityPlayer) pilot).isUser();"),
                "a player pilot must only control the vehicle on the client owning that local player");
        assertTrue(body.contains("return !world.isRemote;"),
                "unmanned vehicles simulate on the logical server (effective AI)");
        assertFalse(body.contains(": true"), "server must never treat a player pilot as local-controller");
    }

    @Test
    public void vehicleControlsApplyEngineTargetDirectlyWithoutReflection() throws Exception {
        String src = source("network/VehicleControls.java");
        assertFalse(src.contains("java.lang.reflect"), "reflection must be gone");
        assertFalse(src.contains("getMethod("), "reflection must be gone");
        assertFalse(src.contains("getDeclaredField("), "reflection must be gone");
        assertTrue(src.contains("instanceof EngineVehicle"), "must check EngineVehicle (setEngineTarget lives there)");
        assertTrue(src.contains("((EngineVehicle) vehicle).setEngineTarget(target)"),
                "must call EngineVehicle.setEngineTarget directly");
    }

    @Test
    public void vehicleTransformsCallEntityMethodsDirectlyWithoutReflection() throws Exception {
        String src = source("entity/weapon/VehicleTransforms.java");
        assertFalse(src.contains("java.lang.reflect"), "reflection must be gone");
        assertFalse(src.contains("getMethod("), "reflection must be gone");
        assertTrue(src.contains("entity.getVehicleNormalTransform().copy()"));
        assertTrue(src.contains("entity.getVehicleTransform().copy()"));
        assertTrue(src.contains("entity.getRoll()"));
        assertTrue(src.contains("entity.adaptPlayerRotation"));
    }

    @Test
    public void enginePowerMessageIsRegisteredAndServerChecksControllingPassenger() throws Exception {
        String handler = source("network/MessageHandler.java");
        assertTrue(handler.contains("NetworkHandler.register(ENGINE_POWER, EnginePowerMessage.class)"));
        String message = source("network/c2s/EnginePowerMessage.java");
        assertTrue(message.contains("getControllingPassenger() == player"));
        assertTrue(message.contains("VehicleControls.setEngineTarget(vehicle, engineTarget)"));
    }

    // ------------------------------------------------------- player rendering

    @Test
    public void playerRendererImplementsUpstreamPostureAndTilt() throws Exception {
        String src = source("client/render/entity/renderer/IAPlayerRenderer.java");
        assertTrue(src.contains("extends RenderPlayer"), "must be a RenderPlayer replacement");
        assertTrue(src.contains("public IAPlayerRenderer(RenderManager renderManager, boolean smallArms)"));
        assertTrue(src.contains("protected void renderLivingAt(AbstractClientPlayer player, double x, double y, double z)"));
        assertTrue(src.contains("protected void applyRotations(AbstractClientPlayer player, float ageInTicks, float rotationYaw, float partialTicks)"));
        // Sneak offset cancel (+0.125 for Shift/throttleDown) and CROUCHING posture (-0.125).
        assertTrue(src.contains("y += 0.125;"));
        assertTrue(src.contains("y -= 0.125;"));
        // Upstream HumanoidModelMixin: riding = SEATED, crouching = CROUCHING.
        assertTrue(src.contains("model.isRiding = posture == PassengerPosture.SEATED;"));
        assertTrue(src.contains("model.isSneak = posture == PassengerPosture.CROUCHING;"));
        // Upstream LivingEntityRendererMixin tilt + seat pivot 0.6 with pitch/roll in radians.
        assertTrue(src.contains("rotationYaw - vehicle.getViewYRot(partialTicks)"));
        assertTrue(src.contains("-vehicle.getViewXRot(partialTicks)"));
        assertTrue(src.contains("-vehicle.getRoll(partialTicks)"));
        assertTrue(src.contains("float pivot = posture == PassengerPosture.SEATED ? 0.6f : 0.0f;"));
        assertTrue(src.contains("Math.toDegrees(-position.pitch())"));
        assertTrue(src.contains("Math.toDegrees(-position.roll())"));
    }

    @Test
    public void playerRendererIsRegisteredDuringInitialization() throws Exception {
        String client = source("ClientMain.java");
        String init = methodBody(client, "public void init(FMLInitializationEvent event)");
        assertTrue(init.contains("registerPlayerRenderer()"),
                "RenderManager only exists after preInit; the swap must run in init()");
        String register = methodBody(client, "private static void registerPlayerRenderer()");
        // 1.12.2 RenderManager.getSkinMap() returns Collections.unmodifiableMap(skinMap):
        // calling put() on it crashes mod init (UnsupportedOperationException, round 22).
        // The private field skinMap (SRG field_178636_l) must be fetched via reflection.
        assertFalse(register.contains("renderManager.getSkinMap()"),
                "getSkinMap() returns an unmodifiable view; put() throws UnsupportedOperationException");
        assertTrue(register.contains("ObfuscationReflectionHelper.findField(RenderManager.class, \"field_178636_l\")"),
                "must fetch the private skinMap field through Forge's SRG remapper");
        assertTrue(register.contains("ReflectionHelper.findField(RenderManager.class, \"skinMap\", \"field_178636_l\")"),
                "must fall back to ReflectionHelper with both raw field names");
        assertTrue(register.contains("field.get(renderManager)"), "must read the mutable skinMap map");
        assertTrue(register.contains("skins.put(\"default\""));
        assertTrue(register.contains("skins.put(\"slim\""));
        assertTrue(register.contains("new IAPlayerRenderer(renderManager, false)"));
        assertTrue(register.contains("new IAPlayerRenderer(renderManager, true)"));
        assertTrue(register.contains("catch (Throwable"), "reflection failure must log, never crash startup");
        String preInit = methodBody(client, "public void preInit(FMLPreInitializationEvent event)");
        assertFalse(preInit.contains("getSkinMap"), "RenderManager is null during preInit");
        assertFalse(preInit.contains("registerPlayerRenderer"), "RenderManager is null during preInit");
    }

    @Test
    public void firstPersonCameraKeepsPlayerLookAndAddsOnlyVehicleTilt() throws Exception {
        String client = source("ClientMain.java");
        assertTrue(client.contains("event.setPitch(event.getPitch() + vehicle.getViewXRot(partialTicks));"));
        assertTrue(client.contains("event.setRoll(event.getRoll() + vehicle.getRoll(partialTicks));"),
                "first-person camera roll must add positive vehicle roll (upstream ZP(+roll)) so the plane reads level");
        assertFalse(client.contains("playerPitch"), "must not subtract/replace the player's look pitch");
        assertFalse(client.contains("playerYaw"), "must not subtract/replace the player's look yaw");
    }

    // ------------------------------------------------------------------ clock

    @Test
    public void gameplayLogicUsesTotalWorldTimeNotDayTime() throws Exception {
        Path root = Paths.get(ROOT);
        List<String> offenders = new ArrayList<>();
        try (java.util.stream.Stream<Path> paths = Files.walk(root)) {
            paths.filter(p -> p.toString().endsWith(".java")).forEach(p -> {
                try {
                    String s = new String(Files.readAllBytes(p), StandardCharsets.UTF_8);
                    if (s.contains(".getWorldTime()")) {
                        offenders.add(p.toString());
                    }
                } catch (IOException e) {
                    fail(e);
                }
            });
        }
        assertTrue(offenders.isEmpty(),
                "1.12.2 World.getWorldTime() is DAY TIME (0..23999, reset by /time set); use getTotalWorldTime(): " + offenders);
        String vehicle = source("entity/VehicleEntity.java");
        assertTrue(vehicle.contains("world.getTotalWorldTime() % t == 0"), "health regeneration clock");
        assertTrue(vehicle.contains("world.getTotalWorldTime() - lastPilotInputReceiveTime >= PILOT_INPUT_TIMEOUT"),
                "pilot input timeout clock");
        assertTrue(source("client/render/entity/renderer/VehicleEntityRenderer.java").contains("getTotalWorldTime() % 24000L"));
    }

    // ------------------------------------------------------------ lang / names

    @Test
    public void itemNamesFollow112DoubleTranslateConvention() throws Exception {
        String lang = lang();
        List<String> ids = registeredItemIds();
        assertEquals(21, ids.size(), "expected the 21 upstream items");
        for (String id : ids) {
            String key = "item.immersive_aircraft." + id;
            assertTrue(hasLangKey(lang, key + ".name"),
                    "missing 1.12.2 display key " + key + ".name");
            assertFalse(hasLangKey(lang, key),
                    "1.12.2 Item.getItemStackDisplayName translates '" + key + "' first, then appends .name; "
                            + "keeping the bare key makes the item display as 'X.name'");
        }
        // Description tooltips use getTranslationKey() + ".description" (single translate).
        assertTrue(hasLangKey(lang, "item.immersive_aircraft.biplane.description"));
        // 1.12.2 Entity.getName() translates "entity.<id>.name".
        assertTrue(hasLangKey(lang, "entity.immersive_aircraft.biplane.name"));
        // Dismount hint shown while sitting still and holding descend.
        assertTrue(hasLangKey(lang, "mount.onboard"));
    }

    @Test
    public void creativeTabLabelResolvesUpstreamItemGroupKey() throws Exception {
        String lang = lang();
        assertTrue(hasLangKey(lang, "itemGroup.immersive_aircraft.immersive_aircraft_tab"));
        String groups = source("ItemGroups.java");
        assertTrue(groups.contains("new CreativeTabs(Main.MOD_ID + \".\" + Main.MOD_ID + \"_tab\")"),
                "1.12.2 prefixes 'itemGroup.' to the label; label must be immersive_aircraft.immersive_aircraft_tab");
    }

    @Test
    public void everyRegisteredItemHasModelAndTexture() throws Exception {
        Path assets = Paths.get("src/main/resources/assets/immersive_aircraft");
        for (String id : registeredItemIds()) {
            Path modelPath = assets.resolve("models/item/" + id + ".json");
            assertTrue(Files.exists(modelPath), "missing item model " + modelPath);
            JsonObject model = new JsonParser().parse(
                    new String(Files.readAllBytes(modelPath), StandardCharsets.UTF_8)).getAsJsonObject();
            assertTrue(model.has("textures"), "item model " + id + " has no textures");
            JsonObject textures = model.getAsJsonObject("textures");
            assertTrue(textures.has("layer0"), "item model " + id + " has no layer0 texture");
            String texture = textures.get("layer0").getAsString();
            int colon = texture.indexOf(':');
            String path = colon >= 0 ? texture.substring(colon + 1) : texture;
            Path png = assets.resolve("textures/" + path + ".png");
            assertTrue(Files.exists(png), "missing item texture " + png + " for " + id);
        }
        // Biplane entity model texture referenced by biplane.bbmodel (textures/entity/biplane.png).
        assertTrue(Files.exists(assets.resolve("textures/entity/biplane.png")));
    }

    private static List<String> registeredItemIds() throws Exception {
        String items = source("Items.java");
        Matcher m = Pattern.compile("register\\(\"([a-z0-9_]+)\"").matcher(items);
        List<String> ids = new ArrayList<>();
        while (m.find()) {
            ids.add(m.group(1));
        }
        return ids;
    }
}
