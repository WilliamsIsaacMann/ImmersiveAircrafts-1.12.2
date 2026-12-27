package immersive_aircraft.entity.weapon;

import immersive_aircraft.cobalt.network.NetworkHandler;
import immersive_aircraft.entity.InventoryVehicleEntity;
import immersive_aircraft.entity.VehicleEntity;
import immersive_aircraft.entity.misc.WeaponMount;
import immersive_aircraft.network.s2c.FireResponse;
import immersive_aircraft.util.math.Matrix4f;
import immersive_aircraft.util.math.Vector3f;
import immersive_aircraft.util.math.Vector4f;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.inventory.IInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.SoundEvent;
import net.minecraft.init.SoundEvents;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.world.WorldServer;

import java.util.Map;
import java.util.Random;

/** 1.12.2 port of upstream entity/weapon/BulletWeapon.java. */
public abstract class BulletWeapon extends Weapon {
    private final Random random = new Random();

    private ItemStack ammoStack = ItemStack.EMPTY;
    private int ammo;

    public BulletWeapon(VehicleEntity entity, ItemStack stack, WeaponMount mount, int slot) {
        super(entity, stack, mount, slot);
    }

    protected float getBarrelLength() {
        return 1.0f;
    }

    protected Vector4f getBarrelOffset() {
        return new Vector4f(0.0f, 0.0f, 0.0f, 1.0f);
    }

    protected int getBulletCount() {
        return 1;
    }

    public void fire(Vector3f direction) {
        // Calculate the position of the barrel
        Vector4f position = getBarrelOffset();
        VehicleEntity entity = getEntity();
        position.mul(getMount().transform());
        position.mul(VehicleTransforms.fullTransform(entity));

        Vector3f speed = new Vector3f((float) entity.motionX, (float) entity.motionY, (float) entity.motionZ);

        // Offset the position by the barrel length
        float barrelLength = getBarrelLength();
        position.add(direction.x * barrelLength, direction.y * barrelLength, direction.z * barrelLength, 0.0f);

        // Spawn bullets
        for (int i = 0; i < getBulletCount(); i++) {
            Entity bullet = getBullet(position, direction);
            if (bullet == null) {
                continue;
            }
            bullet.motionX += speed.x;
            bullet.motionY += speed.y;
            bullet.motionZ += speed.z;
            entity.world.spawnEntity(bullet);
        }

        // Fire particles
        Vector3f particleDirection = new Vector3f(direction.x * 0.25f, direction.y * 0.25f, direction.z * 0.25f);
        particleDirection.add(speed);
        FireResponse fireMessage = new FireResponse(position, particleDirection);
        if (entity.world instanceof WorldServer) {
            for (EntityPlayer player : ((WorldServer) entity.world).playerEntities) {
                NetworkHandler.sendToPlayer(fireMessage, (EntityPlayerMP) player);
            }
        }

        // Play sound
        entity.world.playSound(null, entity.posX, entity.posY, entity.posZ, getSound(),
                SoundCategory.NEUTRAL, 1.0f, random.nextFloat() * 0.2f + 0.9f);
    }

    protected abstract Entity getBullet(Vector4f position, Vector3f direction);

    public SoundEvent getSound() {
        return SoundEvents.ENTITY_ARROW_SHOOT;
    }

    protected boolean spentAmmo(Map<String, Integer> ammunition, int amount) {
        Entity operator = getOperator();
        boolean creative = operator instanceof EntityPlayer && ((EntityPlayer) operator).isCreative();

        if (ammo < amount && getEntity() instanceof InventoryVehicleEntity) {
            IInventory inventory = ((InventoryVehicleEntity) getEntity()).getInventory();
            for (int i = 0; i < inventory.getSizeInventory(); i++) {
                ItemStack stack = inventory.getStackInSlot(i);
                if (stack == null || stack.isEmpty()) {
                    continue;
                }
                String key = stack.getItem().getRegistryName() == null
                        ? "" : stack.getItem().getRegistryName().toString();
                if (ammunition.containsKey(key)) {
                    ammoStack = stack.copy();
                    ammoStack.setCount(1);
                    if (!creative) {
                        ammo += ammunition.get(key);
                        stack.shrink(1);
                    }
                    break;
                }
            }
        }

        if (creative) {
            return true;
        }

        if (ammo <= 0) {
            if (operator instanceof EntityPlayer) {
                ((EntityPlayer) operator).sendStatusMessage(new TextComponentTranslation("immersive_aircraft.out_of_ammo"), true);
            }
            return false;
        }

        ammo -= amount;
        return true;
    }

    public ItemStack getAmmoStack() {
        return ammoStack;
    }

    public int getAmmo() {
        return ammo;
    }
}
