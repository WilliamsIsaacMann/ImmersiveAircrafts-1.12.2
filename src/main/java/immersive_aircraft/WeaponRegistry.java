package immersive_aircraft;

import immersive_aircraft.entity.VehicleEntity;
import immersive_aircraft.entity.bullet.BulletEntity;
import immersive_aircraft.entity.bullet.TinyTNT;
import immersive_aircraft.entity.misc.WeaponMount;
import immersive_aircraft.entity.weapon.*;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.fml.common.Loader;
import net.minecraftforge.fml.common.registry.EntityRegistry;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.util.HashMap;
import java.util.Map;

/** 1.12.2 port of upstream WeaponRegistry.java. */
public final class WeaponRegistry {
    private static final Logger LOGGER = LogManager.getLogger();

    public static final Map<ResourceLocation, WeaponConstructor> REGISTRY = new HashMap<>();
    private static boolean entitiesRegistered;

    static {
        register(Main.locate("rotary_cannon"), RotaryCannon::new);
        register(Main.locate("heavy_crossbow"), HeavyCrossbow::new);
        register(Main.locate("telescope"), Telescope::new);
        register(Main.locate("bomb_bay"), BombBay::new);
    }

    private WeaponRegistry() {
    }

    public static void register(ResourceLocation id, WeaponConstructor constructor) {
        REGISTRY.put(id, constructor);
    }

    public static void bootstrap() {
        // Weapon constructors are registered in the static initializer.
    }

    public static WeaponConstructor get(ItemStack weapon) {
        if (weapon == null || weapon.isEmpty()) {
            return null;
        }
        ResourceLocation id = weapon.getItem().getRegistryName();
        return id == null ? null : REGISTRY.get(id);
    }

    /** Registers the projectile entities during preInit (call once, idempotent). */
    public static void registerEntities(int startId) {
        if (entitiesRegistered) {
            return;
        }
        entitiesRegistered = true;
        Object mod = Loader.instance().activeModContainer();
        EntityRegistry.registerModEntity(Main.locate("bullet"), BulletEntity.class,
                "BulletEntity", startId, mod, 10, 10, true);
        EntityRegistry.registerModEntity(Main.locate("tiny_tnt"), TinyTNT.class,
                "TinyTNT", startId + 1, mod, 10, 10, true);
        LOGGER.info("[immersive_aircraft] registered BulletEntity ({}) and TinyTNT ({})", startId, startId + 1);
    }

    public interface WeaponConstructor {
        Weapon create(VehicleEntity entity, ItemStack itemStack, WeaponMount mount, int slot);
    }
}
