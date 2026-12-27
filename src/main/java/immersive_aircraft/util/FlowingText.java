package immersive_aircraft.util;

import net.minecraft.client.Minecraft;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.TextComponentString;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * 1.12.2 port of upstream FlowingText using ITextComponent and FontRenderer.
 */
public class FlowingText {
    public static List<ITextComponent> wrap(ITextComponent text, int maxWidth) {
        Minecraft client = Minecraft.getMinecraft();
        if (client != null && client.world != null && client.isCallingFromMinecraftThread()) {
            List<String> lines = client.fontRenderer.listFormattedStringToWidth(text.getFormattedText(), maxWidth);
            List<ITextComponent> result = new ArrayList<>(lines.size());
            for (String line : lines) {
                result.add(new TextComponentString(line));
            }
            return result;
        }
        return Collections.singletonList(text);
    }
}
