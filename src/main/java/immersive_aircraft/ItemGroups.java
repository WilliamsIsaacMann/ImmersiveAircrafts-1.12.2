package immersive_aircraft;

import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.TextComponentTranslation;

/**
 * 1.12.2 equivalent of upstream ItemGroups: a single CreativeTabs instance
 * using the same translation key and biplane icon. 1.12.2 builds the
 * translation key as "itemGroup." + label, so the label itself must be
 * "immersive_aircraft.immersive_aircraft_tab" to resolve upstream's key
 * "itemGroup.immersive_aircraft.immersive_aircraft_tab".
 */
public final class ItemGroups {
    public static final CreativeTabs MAIN = new CreativeTabs(Main.MOD_ID + "." + Main.MOD_ID + "_tab") {
        @Override
        public ItemStack createIcon() {
            return new ItemStack(Items.BIPLANE.get());
        }
    };

    private ItemGroups() {
    }

    public static ResourceLocation getIdentifier() {
        return Main.locate(Main.MOD_ID + "_tab");
    }

    public static ITextComponent getDisplayName() {
        return new TextComponentTranslation("itemGroup." + getIdentifier().toString().replace(':', '.'));
    }

    public static ItemStack getIcon() {
        return new ItemStack(Items.BIPLANE.get());
    }

    public static void bootstrap() {
        // MAIN is initialized on first class access; call during preInit to validate.
    }
}
