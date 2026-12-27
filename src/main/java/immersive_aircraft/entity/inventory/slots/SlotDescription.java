package immersive_aircraft.entity.inventory.slots;

import com.google.gson.JsonObject;
import immersive_aircraft.entity.InventoryVehicleEntity;
import net.minecraft.inventory.IInventory;
import net.minecraft.inventory.Slot;
import net.minecraft.item.ItemStack;
import net.minecraft.network.PacketBuffer;
import net.minecraft.util.text.ITextComponent;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * Java 8 / 1.12.2 port of upstream SlotDescription.
 */
public class SlotDescription {
    public static final int MAX_STRING_LENGTH = 32767;

    protected final String type;
    protected final int index;
    protected final int x;
    protected final int y;

    public SlotDescription(String type, int index, int x, int y, JsonObject json) {
        this.type = type;
        this.index = index;
        this.x = x;
        this.y = y;
    }

    public SlotDescription(String type, PacketBuffer buffer) {
        this.type = type;
        this.index = buffer.readInt();
        this.x = buffer.readInt();
        this.y = buffer.readInt();
    }

    /** Convenience overload for callers without an InventoryVehicleEntity. */
    public Slot getSlot(IInventory inventory) {
        return new Slot(inventory, index, x, y);
    }

    public Slot getSlot(InventoryVehicleEntity vehicle, IInventory inventory) {
        return getSlot(inventory);
    }

    public void encode(PacketBuffer buffer) {
        buffer.writeInt(index);
        buffer.writeInt(x);
        buffer.writeInt(y);
    }

    public Optional<List<ITextComponent>> getToolTip() {
        return Optional.empty();
    }

    public interface SlotDescriptionFactory {
        SlotDescription construct(String type, int index, int x, int y, JsonObject json);
    }

    public interface SlotDescriptionDecoder {
        SlotDescription decode(String type, PacketBuffer buffer);
    }

    public String type() {
        return type;
    }

    public int index() {
        return index;
    }

    public int x() {
        return x;
    }

    public int y() {
        return y;
    }

    @Override
    public boolean equals(Object obj) {
        if (this == obj) return true;
        if (obj == null || getClass() != obj.getClass()) return false;
        SlotDescription other = (SlotDescription) obj;
        return index == other.index && x == other.x && y == other.y && Objects.equals(type, other.type);
    }

    @Override
    public int hashCode() {
        return Objects.hash(type, index, x, y);
    }

    @Override
    public String toString() {
        return getClass().getSimpleName() + "[type=" + type + ", index=" + index + ", x=" + x + ", y=" + y + "]";
    }
}
