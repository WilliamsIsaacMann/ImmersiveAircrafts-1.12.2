package immersive_aircraft;

import net.minecraft.util.ResourceLocation;
import net.minecraft.util.SoundEvent;

import java.util.Arrays;
import java.util.List;

/**
 * Canonical 1.12.2 SoundEvent declarations: static final instances registered
 * once from {@link SoundRegistration} during
 * {@code RegistryEvent.Register<SoundEvent>}.
 *
 * <p>Modern Forge/Fabric suppliers cannot be used here: calling
 * {@code ForgeRegistries.SOUND_EVENTS.register(...)} at runtime after registries
 * freeze throws {@code IllegalStateException: The object ... is being added too
 * late}. These fields are the exact objects placed in the registry, so entity
 * ticks can read them directly at any time.</p>
 */
public interface Sounds {
    SoundEvent ENGINE_START = create("engine_start");
    SoundEvent ENGINE_START_BAMBOO_HOPPER = create("engine_start_bamboo_hopper");
    SoundEvent ENGINE_START_WARSHIP = create("engine_start_warship");
    SoundEvent WARSHIP = create("warship");
    SoundEvent PROPELLER = create("propeller");
    SoundEvent PROPELLER_BAMBOO_HOPPER = create("propeller_bamboo_hopper");
    SoundEvent PROPELLER_SMALL = create("propeller_small");
    SoundEvent PROPELLER_TINY = create("propeller_tiny");
    SoundEvent WOOSH = create("woosh");
    SoundEvent REPAIR = create("repair");
    SoundEvent CANNON = create("cannon");
    SoundEvent SHELL_EXPLOSION = create("shell_explosion");
    SoundEvent SHELL_EXPLOSION_1 = create("shell_explosion_1");
    SoundEvent SHELL_EXPLOSION_2 = create("shell_explosion_2");

    static SoundEvent create(String name) {
        ResourceLocation id = new ResourceLocation(Main.MOD_ID, name);
        SoundEvent event = new SoundEvent(id);
        event.setRegistryName(id);
        return event;
    }

    /** All 14 sound events, matching assets/immersive_aircraft/sounds.json. */
    static List<SoundEvent> all() {
        return Arrays.asList(
                ENGINE_START, ENGINE_START_BAMBOO_HOPPER, ENGINE_START_WARSHIP,
                WARSHIP, PROPELLER, PROPELLER_BAMBOO_HOPPER, PROPELLER_SMALL,
                PROPELLER_TINY, WOOSH, REPAIR, CANNON,
                SHELL_EXPLOSION, SHELL_EXPLOSION_1, SHELL_EXPLOSION_2);
    }
}
