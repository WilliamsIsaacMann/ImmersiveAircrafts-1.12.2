package immersive_aircraft.network.s2c;

import immersive_aircraft.cobalt.network.Message;
import immersive_aircraft.item.upgrade.VehicleStat;
import immersive_aircraft.item.upgrade.VehicleUpgrade;
import immersive_aircraft.item.upgrade.VehicleUpgradeRegistry;
import net.minecraft.item.Item;
import net.minecraft.network.PacketBuffer;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.fml.common.registry.ForgeRegistries;

import java.util.HashMap;
import java.util.Map;

/** 1.12.2 port of upstream network/s2c/VehicleUpgradesMessage.java. */
public class VehicleUpgradesMessage implements Message {
    private static final int MAX_STRING_LENGTH = 32767;

    private final Map<Item, VehicleUpgrade> upgrades;

    public VehicleUpgradesMessage() {
        this.upgrades = new HashMap<>(VehicleUpgradeRegistry.INSTANCE.getAll());
    }

    public VehicleUpgradesMessage(Map<Item, VehicleUpgrade> upgrades) {
        this.upgrades = new HashMap<>(upgrades);
    }

    public VehicleUpgradesMessage(PacketBuffer buf) {
        upgrades = new HashMap<>();
        decode(buf);
    }

    public Map<Item, VehicleUpgrade> getUpgrades() {
        return upgrades;
    }

    @Override
    public void encode(PacketBuffer buf) {
        Map<Item, VehicleUpgrade> source = upgrades.isEmpty()
                ? VehicleUpgradeRegistry.INSTANCE.getAll() : upgrades;
        buf.writeInt(source.size());
        for (Map.Entry<Item, VehicleUpgrade> entry : source.entrySet()) {
            ResourceLocation key = ForgeRegistries.ITEMS.getKey(entry.getKey());
            buf.writeString(truncate(key == null ? "" : key.toString()));
            writeUpgrade(buf, entry.getValue());
        }
    }

    private static String truncate(String text) {
        return text.length() <= MAX_STRING_LENGTH ? text : text.substring(0, MAX_STRING_LENGTH);
    }

    protected void writeUpgrade(PacketBuffer buf, VehicleUpgrade upgrade) {
        Map<VehicleStat, Float> upgradeMap = upgrade.getAll();
        buf.writeInt(upgradeMap.size());
        for (Map.Entry<VehicleStat, Float> entry : upgradeMap.entrySet()) {
            buf.writeString(truncate(entry.getKey().name()));
            buf.writeFloat(entry.getValue());
        }
    }

    protected VehicleUpgrade readUpgrade(PacketBuffer buf) {
        VehicleUpgrade upgrade = new VehicleUpgrade();
        int statCount = buf.readInt();
        for (int j = 0; j < statCount; j++) {
            String name = buf.readString(MAX_STRING_LENGTH);
            VehicleStat stat = VehicleStat.STATS.get(name);
            if (stat != null) {
                upgrade.set(stat, buf.readFloat());
            } else {
                buf.readFloat();
            }
        }
        return upgrade;
    }

    @Override
    public void decode(PacketBuffer buf) {
        upgrades.clear();
        int upgradeCount = buf.readInt();
        for (int i = 0; i < upgradeCount; i++) {
            ResourceLocation key = new ResourceLocation(buf.readString(MAX_STRING_LENGTH));
            Item item = ForgeRegistries.ITEMS.getValue(key);
            if (item != null) {
                upgrades.put(item, readUpgrade(buf));
            } else {
                // Still consume the upgrade payload so the buffer stays aligned.
                readUpgrade(buf);
            }
        }
    }

    @Override
    public void receiveClient() {
        VehicleUpgradeRegistry.INSTANCE.replace(upgrades);
    }
}
