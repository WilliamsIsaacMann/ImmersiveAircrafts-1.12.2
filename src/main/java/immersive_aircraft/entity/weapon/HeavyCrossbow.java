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
import net.minecraft.entity.projectile.EntityArrow;
import net.minecraft.entity.projectile.EntityTippedArrow;
import net.minecraft.item.ItemStack;
import net.minecraft.init.Items;

/** 1.12.2 port of upstream entity/weapon/HeavyCrossbow.java. */
public class HeavyCrossbow extends BulletWeapon {
    private static final float MAX_COOLDOWN = 1.0f;
    private float cooldown = 0.0f;

    private final float velocity;
    private final float inaccuracy;

    public HeavyCrossbow(VehicleEntity entity, ItemStack stack, WeaponMount mount, int slot) {
        this(entity, stack, mount, slot, Config.getInstance().heavyCrossBowVelocity, 0.0f);
    }

    public HeavyCrossbow(VehicleEntity entity, ItemStack stack, WeaponMount mount, int slot, float velocity, float inaccuracy) {
        super(entity, stack, mount, slot);
        this.velocity = velocity;
        this.inaccuracy = inaccuracy;
    }

    @Override
    protected float getBarrelLength() {
        return 1.25f;
    }

    @Override
    protected Vector4f getBarrelOffset() {
        return new Vector4f(0.0f, 0.3f, 0.0f, 1.0f);
    }

    public float getVelocity() {
        return velocity;
    }

    public float getInaccuracy() {
        return inaccuracy;
    }

    @Override
    protected Entity getBullet(Vector4f position, Vector3f direction) {
        ItemStack ammo = getAmmoStack();
        EntityTippedArrow arrow = new EntityTippedArrow(getEntity().world, position.x, position.y, position.z);
        arrow.pickupStatus = EntityArrow.PickupStatus.DISALLOWED;
        arrow.shootingEntity = getOperator();
        arrow.setPotionEffect(ammo);
        arrow.shoot(direction.x, direction.y + 0.1f, direction.z, getVelocity(), getInaccuracy());
        return arrow;
    }

    @Override
    public ItemStack getAmmoStack() {
        ItemStack ammoStack = super.getAmmoStack();
        if (ammoStack.isEmpty()) {
            return new ItemStack(Items.ARROW);
        }
        return ammoStack;
    }

    @Override
    public void tick() {
        cooldown -= 1.0f / 20.0f;
    }

    @Override
    public void fire(Vector3f direction) {
        if (spentAmmo(Config.getInstance().arrowAmmunition, 50)) {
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
        Vector3f direction = new Vector3f(0.0f, 0.0f, 1.0f);
        direction.mul(new Matrix3f().set(getMount().transform()));
        direction.mul(VehicleTransforms.normalTransform(getEntity()));
        return direction;
    }

    public float getCooldown() {
        return Math.max(0.0f, cooldown / MAX_COOLDOWN);
    }
}
