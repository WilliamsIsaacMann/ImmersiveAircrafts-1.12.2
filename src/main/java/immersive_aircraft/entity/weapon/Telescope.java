package immersive_aircraft.entity.weapon;

import immersive_aircraft.Main;
import immersive_aircraft.entity.VehicleEntity;
import immersive_aircraft.entity.misc.WeaponMount;
import immersive_aircraft.util.math.Vector3f;
import net.minecraft.entity.Entity;
import net.minecraft.item.ItemStack;
import net.minecraft.util.SoundEvent;
import net.minecraft.init.SoundEvents;

/** 1.12.2 port of upstream entity/weapon/Telescope.java. */
public class Telescope extends Weapon {
    private final RotationalManager rotationalManager = new RotationalManager(this);

    int lastFireTick = 0;

    public Telescope(VehicleEntity entity, ItemStack stack, WeaponMount mount, int slot) {
        super(entity, stack, mount, slot);
    }

    private static SoundEvent scopeSound() {
        SoundEvent woosh = SoundEvent.REGISTRY.getObject(Main.locate("woosh"));
        return woosh == null ? SoundEvents.ENTITY_ITEM_PICKUP : woosh;
    }

    @Override
    public void tick() {
        rotationalManager.tick();
        rotationalManager.pointTo(getEntity());

        lastFireTick--;
        if (lastFireTick == 0) {
            Entity operator = getOperator();
            if (operator != null) {
                operator.world.playSound(null, operator.posX, operator.posY, operator.posZ,
                        scopeSound(), net.minecraft.util.SoundCategory.PLAYERS, 1.0f, 1.15f);
            }
        }
        // No setAnimationVariables call here: upstream only sets the weapon animation
        // variables inside the renderer (WeaponRenderer.render with tickDelta).
    }

    @Override
    public void fire(Vector3f direction) {
        // Telescope has no projectile.
    }

    @Override
    public void clientFire(int index) {
        Entity operator = getOperator();
        if (operator == null) {
            return;
        }
        if (lastFireTick <= 0) {
            operator.world.playSound(null, operator.posX, operator.posY, operator.posZ,
                    scopeSound(), net.minecraft.util.SoundCategory.PLAYERS, 1.0f, 1.0f);
        }
        lastFireTick = 2;
    }

    public Boolean isScoping() {
        return lastFireTick > 0;
    }

    @Override
    public <T extends VehicleEntity> void setAnimationVariables(T entity, float time) {
        super.setAnimationVariables(entity, time);
        float tickDelta = time % 1.0f;
        setAnimationAngles(
                (float) (rotationalManager.getPitch(tickDelta) / Math.PI * 180.0f),
                (float) (rotationalManager.getYaw(tickDelta) / Math.PI * 180.0f),
                (float) (rotationalManager.getRoll(tickDelta) / Math.PI * 180.0f));
    }

    public RotationalManager getRotationalManager() {
        return rotationalManager;
    }
}
