package immersive_aircraft.cobalt.registration;

import net.minecraft.entity.Entity;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.SoundEvent;
import net.minecraftforge.fml.client.registry.IRenderFactory;
import net.minecraftforge.fml.client.registry.RenderingRegistry;
import net.minecraftforge.fml.common.FMLCommonHandler;
import net.minecraftforge.fml.common.registry.ForgeRegistries;
import net.minecraftforge.registries.IForgeRegistry;
import net.minecraftforge.registries.IForgeRegistryEntry;

/**
 * Simple static registration helpers for 1.12.2 Forge registries, replacing
 * upstream cobalt/registration/Registration.java (modern Registry/Supplier API).
 */
public final class Registration {
    public static final String MOD_ID = "immersive_aircraft";

    private Registration() {
    }

    public static <T extends IForgeRegistryEntry<T>> T register(IForgeRegistry<T> registry, ResourceLocation id, T entry) {
        // IForgeRegistryEntry.Impl.setRegistryName throws if called twice, even with the same name.
        if (!id.equals(entry.getRegistryName())) {
            entry.setRegistryName(id);
        }
        registry.register(entry);
        return entry;
    }

    public static <T extends IForgeRegistryEntry<T>> T register(IForgeRegistry<T> registry, String name, T entry) {
        return register(registry, new ResourceLocation(MOD_ID, name), entry);
    }

    /** Returns the already-registered SoundEvent if present; never registers at runtime. */
    public static SoundEvent registerSound(String name) {
        ResourceLocation id = new ResourceLocation(MOD_ID, name);
        SoundEvent existing = ForgeRegistries.SOUND_EVENTS.getValue(id);
        if (existing != null) {
            return existing;
        }
        SoundEvent event = new SoundEvent(id);
        return register(ForgeRegistries.SOUND_EVENTS, id, event);
    }

    public static <T extends Entity> void registerEntityRenderer(Class<T> entityClass, IRenderFactory<? super T> factory) {
        if (FMLCommonHandler.instance().getEffectiveSide().isClient()) {
            RenderingRegistry.registerEntityRenderingHandler(entityClass, factory);
        }
    }
}
