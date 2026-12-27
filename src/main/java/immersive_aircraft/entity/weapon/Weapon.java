package immersive_aircraft.entity.weapon;

import immersive_aircraft.entity.VehicleEntity;
import immersive_aircraft.entity.misc.WeaponMount;
import immersive_aircraft.util.math.Vector3f;
import net.minecraft.entity.Entity;
import net.minecraft.item.ItemStack;

/**
 * 1.12.2 port of upstream entity/weapon/Weapon.java.
 * Animation variables (turret_yaw / turret_pitch / turret_roll plus the upstream
 * yaw / pitch / roll aliases) are published in {@link #ANIMATION_VARIABLES} for
 * the renderer to consume.
 */
public abstract class Weapon {
    public static final java.util.Map<String, Float> ANIMATION_VARIABLES = new java.util.HashMap<>();

    private final VehicleEntity entity;
    private final ItemStack stack;
    private final WeaponMount mount;
    private final int slot;
    private int gunnerOffset;

    public Weapon(VehicleEntity entity, ItemStack stack, WeaponMount mount, int slot) {
        this.entity = entity;
        this.stack = stack;
        this.mount = mount;
        this.slot = slot;
    }

    public VehicleEntity getEntity() {
        return entity;
    }

    public ItemStack getStack() {
        return stack;
    }

    public WeaponMount getMount() {
        return mount;
    }

    public int getSlot() {
        return slot;
    }

    public int getGunnerOffset() {
        return gunnerOffset;
    }

    public void setGunnerOffset(int gunnerOffset) {
        this.gunnerOffset = gunnerOffset;
    }

    public Entity getOperator() {
        return entity.getGunner(gunnerOffset);
    }

    public abstract void tick();

    public abstract void fire(Vector3f direction);

    public abstract void clientFire(int index);

    public <T extends VehicleEntity> void setAnimationVariables(T entity, float time) {
        // nop by default; rotary weapons and telescopes publish their aim angles.
    }

    protected static void setAnimationAngles(float pitchDegrees, float yawDegrees, float rollDegrees) {
        ANIMATION_VARIABLES.put("pitch", pitchDegrees);
        ANIMATION_VARIABLES.put("yaw", yawDegrees);
        ANIMATION_VARIABLES.put("roll", rollDegrees);
        ANIMATION_VARIABLES.put("turret_pitch", pitchDegrees);
        ANIMATION_VARIABLES.put("turret_yaw", yawDegrees);
        ANIMATION_VARIABLES.put("turret_roll", rollDegrees);
    }

    public static float getAnimationVariable(String name) {
        Float value = ANIMATION_VARIABLES.get(name);
        return value == null ? 0.0f : value;
    }
}
