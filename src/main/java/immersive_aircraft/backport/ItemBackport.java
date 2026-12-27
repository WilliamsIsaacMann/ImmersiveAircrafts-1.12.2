package immersive_aircraft.backport;

import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.item.Item;

/**
 * Simple backported item with vanilla-style registry and translation keys.
 */
public class ItemBackport extends Item {
    public ItemBackport(String name, CreativeTabs tab) {
        setRegistryName(name);
        setTranslationKey(BackportMod.MODID + "." + name);
        setCreativeTab(tab);
    }
}
