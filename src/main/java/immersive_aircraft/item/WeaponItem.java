package immersive_aircraft.item;

import immersive_aircraft.entity.misc.WeaponMount;
import net.minecraft.client.util.ITooltipFlag;
import net.minecraft.item.ItemStack;
import net.minecraft.util.text.Style;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.util.text.TextFormatting;
import net.minecraft.world.World;

import javax.annotation.Nullable;
import java.util.List;

/** 1.12.2 port of upstream WeaponItem. */
public class WeaponItem extends DescriptionItem {
    private final WeaponMount.Type mountType;

    public WeaponItem(WeaponMount.Type mountType) {
        super();
        this.mountType = mountType;
    }

    @Override
    public void addInformation(ItemStack stack, @Nullable World worldIn, List<String> tooltip, ITooltipFlag flagIn) {
        tooltip.add(new TextComponentTranslation("item.immersive_aircraft.item.weapon")
                .setStyle(new Style().setColor(TextFormatting.GRAY)).getFormattedText());
        super.addInformation(stack, worldIn, tooltip, flagIn);
    }

    public WeaponMount.Type getMountType() {
        return mountType;
    }
}
