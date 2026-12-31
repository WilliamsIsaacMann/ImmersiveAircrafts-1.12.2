package immersive_aircraft.item;

import immersive_aircraft.util.FlowingText;
import net.minecraft.client.util.ITooltipFlag;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.Style;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.util.text.TextFormatting;
import net.minecraft.world.World;
import net.minecraftforge.fml.common.FMLCommonHandler;
import net.minecraftforge.fml.relauncher.Side;

import javax.annotation.Nullable;
import java.util.List;

/** 1.12.2 port of upstream DescriptionItem: italic gray wrapped tooltip. */
public abstract class DescriptionItem extends Item {
    public DescriptionItem() {
        super();
    }

    @Override
    public void addInformation(ItemStack stack, @Nullable World worldIn, List<String> tooltip, ITooltipFlag flagIn) {
        super.addInformation(stack, worldIn, tooltip, flagIn);

        boolean client = FMLCommonHandler.instance().getEffectiveSide() == Side.CLIENT;
        if (client) {
            ItemTooltips.appendUpgradeCategory(stack, tooltip);
        }

        ITextComponent text = new TextComponentTranslation(getTranslationKey() + ".description")
                .setStyle(new Style().setColor(TextFormatting.GRAY).setItalic(true));
        List<ITextComponent> lines = client
                ? FlowingText.wrap(text, 180)
                : java.util.Collections.singletonList(text);
        for (ITextComponent line : lines) {
            tooltip.add(line.getFormattedText());
        }

        if (client) {
            ItemTooltips.appendUpgradeStats(stack, tooltip);
        }
    }
}
