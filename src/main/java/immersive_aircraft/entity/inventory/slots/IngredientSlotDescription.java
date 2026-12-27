package immersive_aircraft.entity.inventory.slots;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import immersive_aircraft.entity.InventoryVehicleEntity;
import immersive_aircraft.util.Utils;
import net.minecraft.inventory.IInventory;
import net.minecraft.inventory.Slot;
import net.minecraft.network.PacketBuffer;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.Predicate;

/**
 * 1.12.2 equivalent of upstream IngredientSlotDescription.
 * Instead of the modern Ingredient codec / DataComponents, accepted items are stored
 * as registry-name strings or #oredict entries, with a maxStackSize int.
 */
public class IngredientSlotDescription extends TooltippedSlotDescription {
    final List<String> acceptedIds;
    final int maxStackSize;

    public IngredientSlotDescription(String type, int index, int x, int y, JsonObject json) {
        this(type, index, x, y, json, parseIds(json), Utils.getIntElement(json, "maxStackSize", 64));
    }

    public IngredientSlotDescription(String type, int index, int x, int y, JsonObject json,
                                     List<String> acceptedIds, int maxStackSize) {
        super(type, index, x, y, json);
        this.acceptedIds = Collections.unmodifiableList(new ArrayList<>(acceptedIds));
        this.maxStackSize = maxStackSize;
    }

    public IngredientSlotDescription(String type, PacketBuffer buffer) {
        super(type, buffer);
        int count = buffer.readInt();
        List<String> ids = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            ids.add(buffer.readString(SlotDescription.MAX_STRING_LENGTH));
        }
        this.acceptedIds = Collections.unmodifiableList(ids);
        this.maxStackSize = buffer.readInt();
    }

    private static List<String> parseIds(JsonObject json) {
        List<String> ids = new ArrayList<>();
        JsonElement element = json.get("ingredient");
        if (element == null || element.isJsonNull()) {
            return ids;
        }
        if (element.isJsonPrimitive()) {
            ids.add(element.getAsString());
        } else if (element.isJsonArray()) {
            JsonArray array = element.getAsJsonArray();
            for (JsonElement entry : array) {
                if (entry.isJsonPrimitive()) {
                    ids.add(entry.getAsString());
                } else if (entry.isJsonObject()) {
                    JsonObject o = entry.getAsJsonObject();
                    if (o.has("item")) ids.add(o.get("item").getAsString());
                    else if (o.has("tag")) ids.add("#" + o.get("tag").getAsString());
                }
            }
        } else if (element.isJsonObject()) {
            JsonObject o = element.getAsJsonObject();
            if (o.has("item")) ids.add(o.get("item").getAsString());
            else if (o.has("tag")) ids.add("#" + o.get("tag").getAsString());
        }
        return ids;
    }

    public Predicate<net.minecraft.item.ItemStack> getIngredient() {
        return stack -> {
            if (acceptedIds.isEmpty()) return true;
            for (String id : acceptedIds) {
                if (SlotPredicates.matchesId(stack, id)) return true;
            }
            return false;
        };
    }

    @Override
    public Slot getSlot(IInventory inventory) {
        return new IngredientSlot(acceptedIds, maxStackSize, inventory, index, x, y);
    }

    @Override
    public Slot getSlot(InventoryVehicleEntity vehicle, IInventory inventory) {
        return getSlot(inventory);
    }

    @Override
    public void encode(PacketBuffer buffer) {
        super.encode(buffer);
        buffer.writeInt(acceptedIds.size());
        for (String id : acceptedIds) {
            buffer.writeString(id);
        }
        buffer.writeInt(maxStackSize);
    }

    @Override
    public boolean equals(Object obj) {
        if (!super.equals(obj)) return false;
        IngredientSlotDescription other = (IngredientSlotDescription) obj;
        return maxStackSize == other.maxStackSize && acceptedIds.equals(other.acceptedIds);
    }

    @Override
    public int hashCode() {
        return 31 * (31 * super.hashCode() + maxStackSize) + acceptedIds.hashCode();
    }
}
