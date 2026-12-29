package immersive_aircraft;

import net.minecraft.util.SoundEvent;
import net.minecraftforge.event.RegistryEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

/**
 * Registers every {@link Sounds} event during Forge's sound registry event
 * (the 1.12.2 equivalent of modern DeferredRegister / RegistrySupplier).
 * No registration happens when an entity plays a sound at runtime.
 */
@Mod.EventBusSubscriber(modid = Main.MOD_ID)
public final class SoundRegistration {
    private SoundRegistration() {
    }

    @SubscribeEvent
    public static void registerSounds(RegistryEvent.Register<SoundEvent> event) {
        event.getRegistry().registerAll(Sounds.all().toArray(new SoundEvent[0]));
    }
}
