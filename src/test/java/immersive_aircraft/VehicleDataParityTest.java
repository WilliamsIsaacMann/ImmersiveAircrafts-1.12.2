package immersive_aircraft;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import immersive_aircraft.entity.PassengerPosture;
import immersive_aircraft.entity.inventory.VehicleInventoryDescription;
import immersive_aircraft.entity.inventory.slots.SlotDescription;
import immersive_aircraft.entity.misc.BoundingBoxDescriptor;
import immersive_aircraft.entity.misc.PassengerPositionDescriptor;
import immersive_aircraft.entity.misc.TrailDescriptor;
import immersive_aircraft.entity.misc.VehicleData;
import immersive_aircraft.entity.misc.WeaponMount;
import immersive_aircraft.item.upgrade.VehicleStat;
import immersive_aircraft.util.math.Vector3f;
import io.netty.buffer.Unpooled;
import net.minecraft.network.PacketBuffer;
import org.junit.jupiter.api.Test;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

public class VehicleDataParityTest {
    private static JsonObject readJson(String path) throws Exception {
        try (InputStream stream = VehicleDataParityTest.class.getResourceAsStream(path)) {
            assertNotNull(stream, "Missing classpath resource: " + path);
            return new JsonParser().parse(new InputStreamReader(stream, StandardCharsets.UTF_8)).getAsJsonObject();
        }
    }

    private static void assertProperty(VehicleData data, VehicleStat stat, float expected) {
        assertEquals(expected, data.getProperties().get(stat), 1e-6f, "property " + stat.name());
    }

    @Test
    public void biplanePropertiesMatchUpstream() throws Exception {
        VehicleData data = new VehicleData(readJson("/data/immersive_aircraft/aircraft/biplane.json"));
        assertEquals(VehicleStat.STATS.size(), data.getProperties().size());
        assertProperty(data, VehicleStat.FUEL, 1.25f);
        assertProperty(data, VehicleStat.YAW_SPEED, 5.0f);
        assertProperty(data, VehicleStat.PITCH_SPEED, 4.0f);
        assertProperty(data, VehicleStat.ENGINE_SPEED, 0.0275f);
        assertProperty(data, VehicleStat.FRICTION, 0.001f);
        assertProperty(data, VehicleStat.HORIZONTAL_DECAY, 0.995f);
        assertProperty(data, VehicleStat.VERTICAL_DECAY, 0.995f);
        assertProperty(data, VehicleStat.GROUND_FRICTION, 0.85f);
        assertProperty(data, VehicleStat.BRAKE_FACTOR, 0.98f);
        assertProperty(data, VehicleStat.PUSH_SPEED, 0.03f);
        assertProperty(data, VehicleStat.GLIDE_FACTOR, 0.05f);
        assertProperty(data, VehicleStat.LIFT, 0.15f);
        assertProperty(data, VehicleStat.ROLL_FACTOR, 45.0f);
        assertProperty(data, VehicleStat.GROUND_PITCH, 4.0f);
        assertProperty(data, VehicleStat.WIND, 0.025f);
        assertProperty(data, VehicleStat.MASS, 1.0f);
        assertProperty(data, VehicleStat.ACCELERATION, 1.0f);
        assertProperty(data, VehicleStat.DURABILITY, 1.0f);
    }

    @Test
    public void biplaneInventorySlotsMatchUpstreamPlusThreeUpgradesAndTorch() throws Exception {
        VehicleData data = new VehicleData(readJson("/data/immersive_aircraft/aircraft/biplane.json"));
        VehicleInventoryDescription inventory = data.getInventoryDescription();
        // Upstream 24 slots plus 3 extra upgrade slots and 1 dedicated torch slot.
        assertEquals(28, inventory.getInventorySize());
        assertEquals(27, inventory.getLastSyncIndex());
        assertEquals(108, inventory.getHeight());

        List<SlotDescription> slots = inventory.getSlots();
        assertSlot(slots.get(0), "booster", 0, 17, 66);
        assertSlot(slots.get(1), "weapon", 1, 50, 24);
        assertSlot(slots.get(2), "banner", 2, 72, 24);
        assertSlot(slots.get(3), "upgrade", 3, 50, 46);
        assertSlot(slots.get(4), "upgrade", 4, 72, 46);
        assertSlot(slots.get(5), "upgrade", 5, 50, 68);
        assertSlot(slots.get(6), "upgrade", 6, 72, 68);
        assertSlot(slots.get(7), "boiler", 7, 17, 40);
        assertEquals(16, inventory.getSlots("inventory").size());
        assertEquals(7, inventory.getSlots("upgrade").size());
        assertEquals(1, inventory.getSlots("torch").size());
        assertSlot(inventory.getSlots("inventory").get(0), "inventory", 8, 98, 18);
        assertSlot(inventory.getSlots("inventory").get(15), "inventory", 23, 152, 72);
        assertSlot(slots.get(24), "upgrade", 24, 50, 90);
        assertSlot(slots.get(25), "upgrade", 25, 72, 90);
        assertSlot(slots.get(26), "upgrade", 26, 94, 90);
        assertSlot(slots.get(27), "torch", 27, 17, 90);
    }

    private static void assertSlot(SlotDescription slot, String type, int index, int x, int y) {
        assertEquals(type, slot.type());
        assertEquals(index, slot.index());
        assertEquals(x, slot.x());
        assertEquals(y, slot.y());
    }

    @Test
    public void biplaneMountsPassengersBoxesAndTrails() throws Exception {
        VehicleData data = new VehicleData(readJson("/data/immersive_aircraft/aircraft/biplane.json"));

        Map<Integer, Map<WeaponMount.Type, List<WeaponMount>>> mounts = data.getWeaponMounts();
        assertEquals(1, mounts.size());
        Map<WeaponMount.Type, List<WeaponMount>> weaponSlots = mounts.get(1);
        assertNotNull(weaponSlots);
        assertEquals(1, weaponSlots.get(WeaponMount.Type.ROTATING).size());
        assertEquals(2, weaponSlots.get(WeaponMount.Type.FRONT).size());
        assertEquals(2, weaponSlots.get(WeaponMount.Type.DROP).size());
        assertTrue(weaponSlots.get(WeaponMount.Type.ROTATING).get(0).blocking());
        Vector3f rotatingPos = weaponSlots.get(WeaponMount.Type.ROTATING).get(0).transform
                .transformPosition(0.0f, 0.0f, 0.0f, new Vector3f());
        assertEquals(0.0f, rotatingPos.x(), 1e-5f);
        assertEquals(0.9f, rotatingPos.y(), 1e-5f);
        assertEquals(-1.1875f, rotatingPos.z(), 1e-5f);

        assertEquals(1, data.getPassengerPositions().size());
        assertEquals(1, data.getPassengerPositions().get(0).size());
        PassengerPositionDescriptor seat = data.getPassengerPosition(1, 0);
        assertNotNull(seat);
        assertEquals(0.0f, seat.x(), 1e-6f);
        assertEquals(0.375f, seat.y(), 1e-6f);
        assertEquals(-0.6f, seat.z(), 1e-6f);
        assertEquals(PassengerPosture.SEATED, seat.posture());
        assertNull(data.getPassengerPosition(0, 0));
        assertNull(data.getPassengerPosition(1, 1));

        assertEquals(14, data.getBoundingBoxes().size());
        BoundingBoxDescriptor firstBox = data.getBoundingBoxes().get(0);
        assertEquals(1.0f, firstBox.width(), 1e-6f);
        assertEquals(0.7f, firstBox.height(), 1e-6f);
        assertEquals(0.75f, firstBox.x(), 1e-6f);
        assertEquals(0.65f, firstBox.y(), 1e-6f);
        assertEquals(1.125f, firstBox.z(), 1e-6f);

        assertEquals(2, data.getTrails().size());
        TrailDescriptor trail = data.getTrails().get(0);
        assertEquals(-3.75f, trail.x(), 1e-6f);
        assertEquals(0.25f, trail.y(), 1e-6f);
        assertEquals(0.6f, trail.z(), 1e-6f);
        assertEquals(0.15f, trail.size(), 1e-6f);
        assertEquals(1.0f, trail.gray(), 1e-6f);
        assertEquals(40, trail.length());
    }

    @Test
    public void byteBufEncodeDecodeRoundTrip() throws Exception {
        VehicleData original = new VehicleData(readJson("/data/immersive_aircraft/aircraft/biplane.json"));
        PacketBuffer buffer = new PacketBuffer(Unpooled.buffer());
        original.encode(buffer);
        VehicleData decoded = new VehicleData(buffer);
        assertEquals(0, buffer.readableBytes(), "All bytes must be consumed");
        assertEquals(original, decoded);
        assertEquals(original.getProperties(), decoded.getProperties());
        assertEquals(original.getInventoryDescription(), decoded.getInventoryDescription());
        assertEquals(original.getBoundingBoxes(), decoded.getBoundingBoxes());
        assertEquals(original.getTrails(), decoded.getTrails());
        assertEquals(original.getPassengerPositions(), decoded.getPassengerPositions());
    }
}
