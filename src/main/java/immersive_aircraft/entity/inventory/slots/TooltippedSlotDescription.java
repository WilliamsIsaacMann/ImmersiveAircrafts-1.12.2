package immersive_aircraft.entity.inventory.slots;

import com.google.gson.JsonObject;
import net.minecraft.network.PacketBuffer;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.TextComponentTranslation;

import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

public abstract class TooltippedSlotDescription extends SlotDescription {
    public TooltippedSlotDescription(String type, int index, int x, int y, JsonObject json) {
        super(type, index, x, y, json);
    }

    public TooltippedSlotDescription(String type, PacketBuffer buffer) {
        super(type, buffer);
    }

    @Override
    public Optional<List<ITextComponent>> getToolTip() {
        return Optional.of(Collections.singletonList(
                new TextComponentTranslation("immersive_aircraft.slot." + type().toLowerCase(Locale.ROOT))
        ));
    }
}
