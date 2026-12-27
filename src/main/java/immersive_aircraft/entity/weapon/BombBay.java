package immersive_aircraft.entity.weapon;

import immersive_aircraft.cobalt.network.NetworkHandler;
import immersive_aircraft.config.Config;
import immersive_aircraft.entity.VehicleEntity;
import immersive_aircraft.entity.misc.WeaponMount;
import immersive_aircraft.network.c2s.FireMessage;
import immersive_aircraft.util.math.Matrix3f;
import immersive_aircraft.util.math.Vector3f;
import immersive_aircraft.util.math.Vector4f;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityList;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;

/** 1.12.2 port of upstream entity/weapon/BombBay.java. */
public class BombBay extends BulletWeapon {
    private static final float MAX_COOLDOWN = 1.0f;
    private float cooldown = 0.0f;

    public BombBay(VehicleEntity entity, ItemStack stack, WeaponMount mount, int slot) {
        super(entity, stack, mount, slot);
    }

    @Override
    protected float getBarrelLength() {
        return 0.25f;
    }

    @Override
    protected Vector4f getBarrelOffset() {
        return new Vector4f(0.0f, -0.8f, 0.0f, 1.0f);
    }

    public float getVelocity() {
        return 0.0f;
    }

    @Override
    protected Entity getBullet(Vector4f position, Vector3f direction) {
        Vector3f vel = direction.copy().mul(getVelocity());

        ItemStack stack = getAmmoStack();
        String key = (stack == null || stack.isEmpty() || stack.getItem().getRegistryName() == null)
                ? "minecraft:tnt" : stack.getItem().getRegistryName().toString();
        String identifier = Config.getInstance().bombBayEntity.getOrDefault(key, "immersive_aircraft:tiny_tnt");
        NBTTagCompound compoundTag = new NBTTagCompound();
        compoundTag.setString("id", identifier);
        compoundTag.setInteger("Fuse", 80);
        Entity entity = EntityList.createEntityFromNBT(compoundTag, getEntity().world);
        if (entity != null) {
            entity.setPositionAndRotation(position.x, position.y, position.z, getEntity().rotationYaw, getEntity().rotationPitch);
            entity.motionX = vel.x;
            entity.motionY = vel.y;
            entity.motionZ = vel.z;
        }
        return entity;
    }

    @Override
    public void tick() {
        cooldown -= 1.0f / 20.0f;
    }

    @Override
    public void fire(Vector3f direction) {
        if (spentAmmo(Config.getInstance().bombBayAmmunition, 20)) {
            super.fire(direction);
        }
    }

    @Override
    public void clientFire(int index) {
        if (cooldown <= 0.0f) {
            cooldown = MAX_COOLDOWN;
            NetworkHandler.sendToServer(new FireMessage(getSlot(), index, getDirection()));
        }
    }

    private Vector3f getDirection() {
        Vector3f direction = new Vector3f(0.0f, 1.0f, 0.0f);
        direction.mul(new Matrix3f().set(getMount().transform()));
        direction.mul(VehicleTransforms.normalTransform(getEntity()));
        return direction;
    }
}
