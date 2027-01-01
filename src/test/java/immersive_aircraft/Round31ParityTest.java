package immersive_aircraft;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import immersive_aircraft.entity.inventory.SparseSimpleInventory;
import immersive_aircraft.entity.inventory.VehicleInventoryDescription;
import immersive_aircraft.entity.inventory.slots.SlotPredicates;
import immersive_aircraft.entity.misc.DamagePerformance;
import immersive_aircraft.entity.misc.VehicleData;
import io.netty.buffer.Unpooled;
import net.minecraft.init.Blocks;
import net.minecraft.item.ItemStack;
import net.minecraft.network.PacketBuffer;
import org.junit.jupiter.api.Test;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;

import static org.junit.jupiter.api.Assertions.*;

/** Guards progressive damage performance, 7 upgrade slots + torch slot and dynamic torch light. */
public class Round31ParityTest {
    private static String source(String relative) throws Exception {
        return new String(Files.readAllBytes(Paths.get("src/main/java/" + relative)), StandardCharsets.UTF_8);
    }

    private static JsonObject biplaneJson() throws Exception {
        try (InputStream in = Round31ParityTest.class.getResourceAsStream("/data/immersive_aircraft/aircraft/biplane.json")) {
            assertNotNull(in, "biplane.json must be packaged");
            return new JsonParser().parse(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
        }
    }

    @Test
    public void damagePerformanceIsTenPercentCalmerAndRetainsEightyFivePercentSpeed() {
        assertEquals(0.90f, DamagePerformance.BASE_SPEED_FACTOR, 1e-5f);
        assertEquals(0.85f, DamagePerformance.MIN_HEALTH_SPEED, 1e-5f);
        assertEquals(0.45f, DamagePerformance.MIN_HEALTH_CONTROL, 1e-5f);
        assertEquals(0.80f, DamagePerformance.DAMAGE_TOLERANCE, 1e-5f);

        assertEquals(0.90f, DamagePerformance.speedFactor(1.0f), 1e-5f);
        assertEquals(0.765f, DamagePerformance.speedFactor(0.0f), 1e-5f);
        assertEquals(0.85f * DamagePerformance.speedFactor(1.0f), DamagePerformance.speedFactor(0.0f), 1e-5f);
        assertEquals(0.85f, DamagePerformance.boostFactor(0.0f), 1e-5f);
        assertEquals(1.0f, DamagePerformance.boostFactor(1.0f), 1e-5f);
        // Mild damage (down to 80% health) keeps full structural performance.
        assertEquals(0.90f, DamagePerformance.speedFactor(0.85f), 1e-5f);
        assertEquals(DamagePerformance.TAKEOFF_LIFT_COMPENSATION, DamagePerformance.liftFactor(0.85f), 1e-5f);
        assertEquals(DamagePerformance.TAKEOFF_LIFT_COMPENSATION, DamagePerformance.climbFactor(0.85f), 1e-5f);
        // Below tolerance climb degrades linearly to a positive floor, while the lift
        // coefficient is compensated by comp/healthSpeed so the lower damaged top speed
        // still saturates lift and allows takeoff at full speed for any health.
        float tHalf = 0.5f / DamagePerformance.DAMAGE_TOLERANCE;
        float comp = DamagePerformance.TAKEOFF_LIFT_COMPENSATION;
        assertEquals(comp, DamagePerformance.liftFactor(1.0f), 1e-5f);
        assertEquals(comp / DamagePerformance.healthSpeed(0.5f), DamagePerformance.liftFactor(0.5f), 1e-5f);
        assertEquals(comp * (DamagePerformance.MIN_HEALTH_CLIMB
                        + (1.0f - DamagePerformance.MIN_HEALTH_CLIMB) * tHalf),
                DamagePerformance.climbFactor(0.5f), 1e-5f);
        assertEquals(comp / DamagePerformance.healthSpeed(0.0f), DamagePerformance.liftFactor(0.0f), 1e-5f);
        assertEquals(comp * DamagePerformance.MIN_HEALTH_CLIMB, DamagePerformance.climbFactor(0.0f), 1e-5f);
        assertTrue(DamagePerformance.liftFactor(0.0f) > 0.0f, "a wreck must still have lift");
        assertTrue(DamagePerformance.climbFactor(0.0f) > 0.0f, "a wreck must still have slow climb");
        assertEquals(0.45f, DamagePerformance.controlFactor(0.0f), 1e-5f);
        assertEquals(1.0f, DamagePerformance.startupDelayFactor(1.0f), 1e-5f);
        assertEquals(4.0f, DamagePerformance.startupDelayFactor(0.0f), 1e-5f);
        assertEquals(1.0f, DamagePerformance.startupDelayFactor(Float.NaN), 1e-5f);
        assertEquals(1.0f, DamagePerformance.propellerFactor(1.0f), 1e-5f);
        assertEquals(0.55f, DamagePerformance.propellerFactor(0.0f), 1e-5f);
        assertEquals(1.0f, DamagePerformance.propellerFactor(Float.NaN), 1e-5f);

        float previousSpeed = DamagePerformance.speedFactor(1.0f);
        float previousLift = DamagePerformance.liftFactor(1.0f);
        float previousClimb = DamagePerformance.climbFactor(1.0f);
        float previousControl = DamagePerformance.controlFactor(1.0f);
        for (int i = 1; i <= 10; i++) {
            float h = 1.0f - i / 10.0f;
            float speed = DamagePerformance.speedFactor(h);
            float lift = DamagePerformance.liftFactor(h);
            float climb = DamagePerformance.climbFactor(h);
            float control = DamagePerformance.controlFactor(h);
            assertTrue(speed <= previousSpeed, "speed must degrade monotonically");
            assertTrue(lift >= previousLift, "lift coefficient must compensate for lower damaged speed");
            assertTrue(climb <= previousClimb, "climb must degrade monotonically");
            assertTrue(control <= previousControl, "control must degrade monotonically");
            assertTrue(climb <= lift, "climb authority must not exceed lift efficiency");
            if (h < DamagePerformance.DAMAGE_TOLERANCE) {
                assertTrue(speed < previousSpeed, "speed must fall below the tolerance window");
                assertTrue(lift > previousLift, "lift compensation must rise below the tolerance window");
                assertTrue(climb < previousClimb, "climb must fall below the tolerance window");
                assertTrue(control < previousControl, "control must fall below the tolerance window");
            }
            previousSpeed = speed;
            previousLift = lift;
            previousClimb = climb;
            previousControl = control;
        }
        assertEquals(DamagePerformance.speedFactor(1.0f), DamagePerformance.speedFactor(2.0f), 1e-5f);
        assertEquals(DamagePerformance.speedFactor(1.0f), DamagePerformance.speedFactor(Float.NaN), 1e-5f);
        assertEquals(DamagePerformance.speedFactor(0.0f), DamagePerformance.speedFactor(-3.0f), 1e-5f);
    }

    @Test
    public void healthyCruiseReachesTakeoffLiftDespiteTenPercentCalmerThrust() {
        // Upstream longitudinal balance: thrust = enginePower^2 * engineSpeed * 1.25 * taper,
        // taper = clamp((1 - forwardSpeed/maxSpeed)/0.25, 0, 1), forwardSpeed = v * 20,
        // opposed by HORIZONTAL_DECAY 0.995 * FRICTION 0.999 per tick.
        float engineSpeed = 0.0275f;
        float maxSpeed = engineSpeed * 500.0f * DamagePerformance.BASE_SPEED_FACTOR;
        float decay = (1.0f - 0.995f * 0.999f);
        double low = 0.0;
        double high = 0.8;
        for (int i = 0; i < 80; i++) {
            double v = 0.5 * (low + high);
            float taper = (float) MathHelperClamp((1.0 - v * 20.0 / maxSpeed) / 0.25, 0.0, 1.0);
            float thrust = (float) (Math.pow(1.0, 2.0) * engineSpeed * 1.25) * DamagePerformance.BASE_SPEED_FACTOR * taper;
            if (thrust > decay * v) low = v;
            else high = v;
        }
        double cruise = 0.5 * (low + high);
        double liftAtCruise = cruise * 0.15 * 10.0 * DamagePerformance.liftFactor(1.0f);
        assertTrue(liftAtCruise >= 1.0,
                "healthy 10%-calmer cruise must still saturate lift (cruise=" + cruise + ", lift=" + liftAtCruise + ")");
        assertTrue(cruise < 0.674,
                "unboosted cruise must actually be slower than upstream (cruise=" + cruise + ")");
    }

    @Test
    public void mildDamageRemainsClimbableWhileHeavyDamageStruggles() {
        // Same longitudinal balance as healthyCruiseReachesTakeoffLiftDespiteTenPercentCalmerThrust.
        float engineSpeed = 0.0275f;
        float maxSpeed = engineSpeed * 500.0f * DamagePerformance.BASE_SPEED_FACTOR;
        float decay = (1.0f - 0.995f * 0.999f);
        double low = 0.0;
        double high = 0.8;
        for (int i = 0; i < 80; i++) {
            double v = 0.5 * (low + high);
            float taper = (float) MathHelperClamp((1.0 - v * 20.0 / maxSpeed) / 0.25, 0.0, 1.0);
            float thrust = (float) (Math.pow(1.0, 2.0) * engineSpeed * 1.25)
                    * DamagePerformance.BASE_SPEED_FACTOR * taper;
            if (thrust > decay * v) low = v;
            else high = v;
        }
        double cruise = 0.5 * (low + high);

        // Two survival punches leave ~0.667 health: aerodynamic lift plus nose-up thrust
        // must still beat gravity so the pilot can pull out of a dive / climb.
        float mild = 0.667f;
        double mildCruise = cruise * DamagePerformance.healthSpeed(mild);
        double mildLift = mildCruise * 0.15 * 10.0 * DamagePerformance.liftFactor(mild);
        double mildGravity = DamagePerformance.GRAVITY * (1.0 - Math.min(1.0, mildLift));
        double mildUpwardThrust = engineSpeed * 1.25
                * DamagePerformance.speedFactor(mild) * DamagePerformance.climbFactor(mild)
                * Math.sin(Math.toRadians(20.0));
        assertTrue(mildLift >= 1.0d, "mildly damaged plane must saturate lift at its own max speed");
        assertTrue(mildUpwardThrust > mildGravity,
                "mild damage must remain climbable (up=" + mildUpwardThrust + ", gravity=" + mildGravity + ")");

        // At half health climb authority is reduced but still positive (slow lift), and at
        // zero health lift compensates the 85% top speed so takeoff still occurs.
        float heavy = 0.5f;
        double heavyCruise = cruise * DamagePerformance.healthSpeed(heavy);
        double heavyLift = heavyCruise * 0.15 * 10.0 * DamagePerformance.liftFactor(heavy);
        double heavyUpwardThrust = engineSpeed * 1.25
                * DamagePerformance.speedFactor(heavy) * DamagePerformance.climbFactor(heavy)
                * Math.sin(Math.toRadians(20.0));
        assertTrue(heavyLift >= 1.0d, "half-health plane must still take off at its own max speed");
        assertTrue(heavyUpwardThrust > 0.0d, "a damaged plane must still produce slow climb");
        assertTrue(heavyUpwardThrust < mildUpwardThrust, "climb must weaken relative to mild damage");
        assertEquals(DamagePerformance.TAKEOFF_LIFT_COMPENSATION / DamagePerformance.healthSpeed(0.0f),
                DamagePerformance.liftFactor(0.0f), 1e-6f);
        assertEquals(DamagePerformance.TAKEOFF_LIFT_COMPENSATION * DamagePerformance.MIN_HEALTH_CLIMB,
                DamagePerformance.climbFactor(0.0f), 1e-6f);
        assertEquals(0.85f * DamagePerformance.speedFactor(1.0f), DamagePerformance.speedFactor(0.0f), 1e-6f);
    }

    private static double MathHelperClamp(double value, double min, double max) {
        return value < min ? min : value > max ? max : value;
    }

    @Test
    public void aircraftPhysicsApplyDamagePerformanceWithoutReplacingUpstreamFormula() throws Exception {
        String airplane = source("immersive_aircraft/entity/AirplaneEntity.java");
        String aircraft = source("immersive_aircraft/entity/AircraftEntity.java");
        String inventory = source("immersive_aircraft/entity/InventoryVehicleEntity.java");

        assertTrue(airplane.contains("ENGINE_THRUST_SCALE = 1.25f"));
        assertTrue(airplane.contains("ENGINE_SPEED_TO_MAX_SPEED = 500.0f"));
        assertTrue(airplane.contains("DamagePerformance.speedFactor(getHealth())"));
        assertTrue(airplane.contains("DamagePerformance.liftFactor(getHealth())"));
        assertTrue(airplane.contains("if (acceleration.y > 0.0f)"));
        assertTrue(airplane.contains("acceleration.y *= DamagePerformance.climbFactor(getHealth());"));
        assertTrue(aircraft.contains("DamagePerformance.controlFactor(getHealth())"));
        assertTrue(aircraft.contains("DamagePerformance.liftFactor(getHealth())"));
        assertTrue(inventory.contains("float thrust = 0.05f * getBoost() / 100.0f * DamagePerformance.boostFactor(getHealth());"));
    }

    @Test
    public void biplaneHasSevenUpgradeSlotsAndOneTorchSlot() throws Exception {
        JsonArray slots = biplaneJson().getAsJsonArray("inventorySlots");
        assertEquals(13, slots.size(), "24 upstream slots + 3 upgrades + 1 torch");
        int upgrades = 0;
        int torches = 0;
        int expanded = 0;
        for (int i = 0; i < slots.size(); i++) {
            JsonObject slot = slots.get(i).getAsJsonObject();
            String type = slot.get("type").getAsString();
            int count = (slot.has("cols") ? slot.get("cols").getAsInt() : 1)
                    * (slot.has("rows") ? slot.get("rows").getAsInt() : 1);
            expanded += count;
            if ("upgrade".equals(type)) upgrades += count;
            if ("torch".equals(type)) torches += count;
        }
        assertEquals(28, expanded, "24 upstream slots + 3 upgrades + 1 torch");
        assertEquals(7, upgrades, "4 upstream upgrade slots + 3 new ones");
        assertEquals(1, torches, "dedicated torch slot");
        assertNotNull(VehicleInventoryDescription.SLOT_TYPES.get("torch"));
        assertNotNull(VehicleInventoryDescription.SLOT_DECODER.get("torch"));
        assertTrue(source("immersive_aircraft/client/gui/SlotRenderer.java").contains("register(\"torch\""));
        String lang = new String(Files.readAllBytes(
                Paths.get("src/main/resources/assets/immersive_aircraft/lang/en_us.lang")), StandardCharsets.UTF_8);
        assertTrue(lang.contains("immersive_aircraft.slot.torch="));
    }

    @Test
    public void vanillaTorchCanActuallyBeInsertedIntoTheTorchSlot() throws Exception {
        if (!net.minecraft.init.Bootstrap.isRegistered()) {
            net.minecraft.init.Bootstrap.register();
        }
        ItemStack torch = new ItemStack(Blocks.TORCH);
        assertTrue(SlotPredicates.isTorch(torch), "vanilla torch must satisfy SlotPredicates.isTorch");
        assertTrue(SlotPredicates.forType("torch").test(torch));
        assertFalse(SlotPredicates.isTorch(ItemStack.EMPTY));
        assertFalse(SlotPredicates.isTorch(new ItemStack(Blocks.DIRT)));

        VehicleData data = new VehicleData(biplaneJson());
        SparseSimpleInventory inventory = new SparseSimpleInventory(data.getInventoryDescription().getInventorySize());
        net.minecraft.inventory.Slot slot = data.getInventoryDescription().getSlots("torch").get(0)
                .getSlot(inventory);
        assertTrue(slot.isItemValid(torch), "GUI torch slot must accept a vanilla torch");
        assertEquals(64, slot.getSlotStackLimit());
        slot.putStack(torch.copy());
        assertEquals(torch.getItem(), inventory.getStackInSlot(slot.getSlotIndex()).getItem());

        // Client-side network decode path must keep the exact same torch predicate.
        PacketBuffer buffer = new PacketBuffer(Unpooled.buffer());
        data.encode(buffer);
        VehicleData decoded = new VehicleData(buffer);
        net.minecraft.inventory.Slot decodedSlot = decoded.getInventoryDescription().getSlots("torch").get(0)
                .getSlot(new SparseSimpleInventory(decoded.getInventoryDescription().getInventorySize()));
        assertTrue(decodedSlot.isItemValid(torch), "network-decoded torch slot must accept a vanilla torch");
        assertEquals(64, decodedSlot.getSlotStackLimit());
    }

    @Test
    public void torchUsesClientDynamicBlockLightWithRestore() throws Exception {
        String manager = source("immersive_aircraft/client/TorchLightManager.java");
        String clientMain = source("immersive_aircraft/ClientMain.java");
        assertTrue(manager.contains("@SideOnly(Side.CLIENT)"));
        assertTrue(manager.contains("world.setLightFor(EnumSkyBlock.BLOCK, pos, want)"));
        assertTrue(manager.contains("world.setLightFor(EnumSkyBlock.BLOCK, pos, original)"));
        assertTrue(manager.contains("originalLight.put(pos, current)"));
        assertTrue(manager.contains("SlotPredicates.isTorch(vehicle.getStackInSlot(i))"));
        assertTrue(manager.contains("prevPosX + (entity.posX - entity.prevPosX) * partialTicks"));
        assertTrue(manager.contains("RADIUS = 8"));
        assertTrue(clientMain.contains("TorchLightManager.instance().update(client.world, event.renderTickTime)"));
        assertTrue(source("immersive_aircraft/client/render/entity/renderer/utils/BBModelRenderer.java")
                .contains("private static int smoothLight(VehicleEntity entity, double x, double y, double z)"));
    }

    @Test
    public void pullUpLiftExistsAtEverySpeedButNeverBeatsFalling() throws Exception {
        double zeroSpeed = DamagePerformance.pullUpLift(1.0f, 0.0d, 1.0f);
        assertTrue(zeroSpeed > 0.0d, "pulling up must have an effect even at zero speed");
        assertTrue(zeroSpeed < DamagePerformance.GRAVITY, "pull-up lift must be weaker than falling");
        assertTrue(zeroSpeed <= DamagePerformance.GRAVITY * DamagePerformance.MAX_PULL_UP_LIFT_FRACTION_OF_GRAVITY);
        assertEquals(zeroSpeed * 0.5d, DamagePerformance.pullUpLift(1.0f, 0.0d, 0.5f), 1e-9d);
        assertEquals(0.0d, DamagePerformance.pullUpLift(1.0f, 0.0d, 0.0f), 1e-9d);
        double wreckPull = DamagePerformance.pullUpLift(0.0f, 0.0d, 1.0f);
        assertTrue(wreckPull > 0.0d && wreckPull < zeroSpeed,
                "a wreck keeps a small pull-up floor, weaker than a healthy plane");
        assertTrue(wreckPull < DamagePerformance.GRAVITY * DamagePerformance.MAX_PULL_UP_LIFT_FRACTION_OF_GRAVITY);
        double midSpeed = DamagePerformance.pullUpLift(1.0f, 0.25d, 1.0f);
        assertTrue(midSpeed > 0.0d && midSpeed < zeroSpeed, "assist must taper smoothly with speed");
        assertEquals(0.0d, DamagePerformance.pullUpLift(1.0f, DamagePerformance.PULL_UP_ASSIST_FADE_SPEED, 1.0f), 1e-9d);
        assertEquals(0.0d, DamagePerformance.pullUpLift(1.0f, Double.NaN, 1.0f), 1e-9d);
        assertTrue(source("immersive_aircraft/entity/AirplaneEntity.java")
                .contains("motionY += DamagePerformance.pullUpLift(getHealth(), forwardSpeed, pullInput)"));
    }

    @Test
    public void rejectedCustomSmokeAndAerodynamicsAreAbsent() throws Exception {
        String root = source("immersive_aircraft/Main.java");
        assertFalse(root.contains("EngineSmoke"));
        assertFalse(Files.exists(Paths.get("src/main/java/immersive_aircraft/entity/misc/Aerodynamics.java")));
        assertFalse(Files.exists(Paths.get("src/main/java/immersive_aircraft/client/particle/EngineSmokeParticle.java")));
        assertFalse(source("immersive_aircraft/entity/VehicleEntity.java").contains("healthSpeed"));
    }
}
