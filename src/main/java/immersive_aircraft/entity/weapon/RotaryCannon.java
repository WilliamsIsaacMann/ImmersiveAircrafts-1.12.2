package immersive_aircraft.entity.weapon;

import immersive_aircraft.Main;
import immersive_aircraft.cobalt.network.NetworkHandler;
import immersive_aircraft.config.Config;
import immersive_aircraft.entity.VehicleEntity;
import immersive_aircraft.entity.bullet.BulletEntity;
import immersive_aircraft.entity.misc.WeaponMount;
import immersive_aircraft.network.c2s.FireMessage;
import immersive_aircraft.util.math.Vector3f;
import immersive_aircraft.util.math.Vector4f;
import net.minecraft.entity.Entity;
import net.minecraft.item.ItemStack;
import net.minecraft.util.SoundEvent;

/** 1.12.2 port of upstream entity/weapon/RotaryCannon.java. */
public class RotaryCannon extends BulletWeapon {
    private final RotationalManager rotationalManager = new RotationalManager(this);

    public RotaryCannon(VehicleEntity entity, ItemStack stack, WeaponMount mount, int slot) {
        super(entity, stack, mount, slot);
    }

    @Override
    protected Vector4f getBarrelOffset() {
        return new Vector4f(0.0f, 0.825f, -0.375f, 1.0f);
    }

    public float getVelocity() {
        return 4.0f;
    }

    public float getInaccuracy() {
        return 1.0f;
    }

    @Override
    protected Entity getBullet(Vector4f position, Vector3f direction) {
        BulletEntity bullet = new BulletEntity(getEntity().world);
        bullet.setDamage(Config.getInstance().rotaryCannonDamage);
        bullet.setPos(position.x, position.y, position.z);
        bullet.setOwner(getOperator());
        bullet.shoot(direction.x, direction.y, direction.z, getVelocity(), getInaccuracy());
        return bullet;
    }

    @Override
    public void tick() {
        rotationalManager.tick();
        rotationalManager.pointTo(getEntity());
        // No setAnimationVariables call here: upstream only sets the weapon animation
        // variables inside the renderer (WeaponRenderer.render with tickDelta).
    }

    @Override
    public void fire(Vector3f direction) {
        if (spentAmmo(Config.getInstance().gunpowderAmmunition, 10)) {
            super.fire(direction);
        }
    }

    @Override
    public SoundEvent getSound() {
        SoundEvent sound = SoundEvent.REGISTRY.getObject(Main.locate("cannon"));
        return sound == null ? new SoundEvent(Main.locate("cannon")) : sound;
    }

    private Vector3f getDirection() {
        return rotationalManager.screenToGlobal(getEntity());
    }

    @Override
    public void clientFire(int index) {
        float old = rotationalManager.roll;
        rotationalManager.roll += 0.25f;
        if (Math.floor(old) != Math.floor(rotationalManager.roll)) {
            NetworkHandler.sendToServer(new FireMessage(getSlot(), index, getDirection()));
        }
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
