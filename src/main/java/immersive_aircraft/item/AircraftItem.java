package immersive_aircraft.item;

import immersive_aircraft.entity.AircraftEntity;
import net.minecraft.world.World;

/** 1.12.2 port of upstream AircraftItem. */
public class AircraftItem extends VehicleItem {
    public interface AircraftConstructor extends VehicleConstructor {
        @Override
        AircraftEntity create(World world);
    }

    public AircraftItem(AircraftConstructor constructor) {
        super(constructor, true);
    }

    public AircraftItem(AircraftConstructor constructor, boolean onWater) {
        super(constructor, onWater);
    }
}
