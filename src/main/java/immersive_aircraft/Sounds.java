package immersive_aircraft;

import immersive_aircraft.cobalt.registration.Registration;
import net.minecraft.util.SoundEvent;

import java.util.function.Supplier;

public interface Sounds {
    Supplier<SoundEvent> ENGINE_START = () -> Registration.registerSound("engine_start");
    Supplier<SoundEvent> ENGINE_START_BAMBOO_HOPPER = () -> Registration.registerSound("engine_start_bamboo_hopper");
    Supplier<SoundEvent> ENGINE_START_WARSHIP = () -> Registration.registerSound("engine_start_warship");
    Supplier<SoundEvent> WARSHIP = () -> Registration.registerSound("warship");
    Supplier<SoundEvent> PROPELLER = () -> Registration.registerSound("propeller");
    Supplier<SoundEvent> PROPELLER_BAMBOO_HOPPER = () -> Registration.registerSound("propeller_bamboo_hopper");
    Supplier<SoundEvent> PROPELLER_SMALL = () -> Registration.registerSound("propeller_small");
    Supplier<SoundEvent> PROPELLER_TINY = () -> Registration.registerSound("propeller_tiny");
    Supplier<SoundEvent> WOOSH = () -> Registration.registerSound("woosh");
    Supplier<SoundEvent> REPAIR = () -> Registration.registerSound("repair");
    Supplier<SoundEvent> CANNON = () -> Registration.registerSound("cannon");

    /**
     * Registers all 11 SoundEvents during preInit, when the Forge registry is open.
     * Lazy suppliers keep class loading (and registry writes) out of mod construction.
     */
    static void bootstrap() {
        ENGINE_START.get();
        ENGINE_START_BAMBOO_HOPPER.get();
        ENGINE_START_WARSHIP.get();
        WARSHIP.get();
        PROPELLER.get();
        PROPELLER_BAMBOO_HOPPER.get();
        PROPELLER_SMALL.get();
        PROPELLER_TINY.get();
        WOOSH.get();
        REPAIR.get();
        CANNON.get();
    }
}
