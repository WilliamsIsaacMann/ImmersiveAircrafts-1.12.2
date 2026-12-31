package immersive_aircraft.entity;

import immersive_aircraft.AircraftStats;
import immersive_aircraft.Main;
import immersive_aircraft.Sounds;
import immersive_aircraft.cobalt.network.NetworkHandler;
import immersive_aircraft.cobalt.registration.CobaltFuelRegistry;
import immersive_aircraft.config.Config;
import immersive_aircraft.entity.inventory.VehicleInventoryDescription;
import immersive_aircraft.entity.inventory.slots.SlotDescription;
import immersive_aircraft.item.upgrade.VehicleStat;
import immersive_aircraft.network.c2s.EnginePowerMessage;
import immersive_aircraft.resources.bbmodel.BBAnimationVariables;
import immersive_aircraft.util.InterpolatedFloat;
import immersive_aircraft.util.Utils;
import immersive_aircraft.util.math.Matrix3f;
import immersive_aircraft.util.math.Matrix4f;
import immersive_aircraft.util.math.Vector3f;
import immersive_aircraft.util.math.Vector4f;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.datasync.DataParameter;
import net.minecraft.network.datasync.DataSerializers;
import net.minecraft.network.datasync.EntityDataManager;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.world.World;

import java.util.EnumMap;
import java.util.List;

/**
 * Simulated engine behavior, ported from upstream EngineVehicle.
 */
public abstract class EngineVehicle extends InventoryVehicleEntity {
    /** Damage smoke starts at 70% health (1.0 = pristine, 0.0 = broken). */
    public static final float SMOKE_START_HEALTH = 0.70f;
    /** At or below 20% health the engine emits thick smoke continuously, even with the engine off. */
    public static final float SMOKE_CRITICAL_HEALTH = 0.20f;

    protected static final DataParameter<Float> ENGINE = EntityDataManager.createKey(EngineVehicle.class, DataSerializers.FLOAT);
    private static final DataParameter<Float> UTILIZATION = EntityDataManager.createKey(EngineVehicle.class, DataSerializers.FLOAT);
    private static final DataParameter<Boolean> LOW_ON_FUEL = EntityDataManager.createKey(EngineVehicle.class, DataSerializers.BOOLEAN);

    public final InterpolatedFloat engineRotation = new InterpolatedFloat();
    public final InterpolatedFloat enginePower = new InterpolatedFloat(20.0f);
    public float engineSpinUpStrength = 0.0f;
    /** Fractional spawn credit for randomized, paced smoke puffs (one exhaust). */
    private float smokeSpawnCredit = 0.0f;
    public float engineSound = 0.0f;
    public int mainWarning = 0;
    public int mslWarning = 0;
    public final EnumMap<Cautions, Integer> cautions = new EnumMap<>(Cautions.class);

    protected enum FuelState {
        NEVER,
        EMPTY,
        FUELED,
        LOW
    }

    public enum Cautions {
        PULL_UP,
        VOID,
        DAMAGED
    }

    FuelState lastFuelState = FuelState.NEVER;

    public static final int TARGET_FUEL = 1000;
    public static final int LOW_FUEL = 900;

    private final int[] fuel;

    public enum GUI_STYLE {
        NONE,
        ENGINE
    }

    public GUI_STYLE getGuiStyle() {
        return GUI_STYLE.ENGINE;
    }

    public EngineVehicle(World world, boolean canExplodeOnCrash) {
        super(world, canExplodeOnCrash);

        fuel = new int[getInventoryDescription().getSlots(VehicleInventoryDescription.BOILER).size()];

        for (Cautions c : Cautions.values()) {
            cautions.put(c, 0);
        }
    }

    @Override
    protected void entityInit() {
        super.entityInit();
        this.dataManager.register(ENGINE, 0.0f);
        this.dataManager.register(UTILIZATION, 0.0f);
        this.dataManager.register(LOW_ON_FUEL, false);
    }

    protected SoundEvent getEngineStartSound() {
        return Sounds.ENGINE_START;
    }

    protected SoundEvent getEngineSound() {
        return Sounds.PROPELLER;
    }

    protected float getEngineVolume() {
        return 0.25f;
    }

    protected float getEnginePitch() {
        return 1.0f;
    }

    protected float getEngineReactionSpeed() {
        return 20.0f;
    }

    public boolean worksUnderWater() {
        return false;
    }

    @Override
    public void tick() {
        super.tick();

        enginePower.setSteps(getEngineReactionSpeed() / getProperties().get(VehicleStat.ACCELERATION));

        enginePower.update(getEngineTarget() * (isInWater() && !worksUnderWater() ? 0.1f : 1.0f));

        engineSpinUpStrength = Math.max(0.0f, engineSpinUpStrength + enginePower.getDiff() - 0.01f);

        if (world.isRemote) {
            engineRotation.update((engineRotation.getValue() + getPropellerSpeed()) % 1000);
        }

        if (!world.isRemote && !isBeingRidden() && getEngineTarget() > 0) {
            setEngineTarget(0.0f);
        }

        if (world.isRemote) {
            engineSound += getEnginePower() * 0.25f;
            if (engineSound > 1.0f) {
                engineSound--;
                if (isFuelLow()) {
                    engineSound -= rand.nextInt(2);
                }
                world.playSound(posX, posY + height * 0.5, posZ, getEngineSound(), getSoundCategory(),
                        Math.min(1.0f, getEngineVolume() + engineSpinUpStrength),
                        (rand.nextFloat() * 0.1f + 0.95f) * getEnginePitch(), false);
            }
        }

        if (fuel.length > 0 && !world.isRemote) {
            consumeFuel(getFuelConsumption());
        }

        if (isBeingRidden()) {
            if (!world.isRemote) {
                refuel();

                if (getControllingPassenger() instanceof EntityPlayerMP) {
                    EntityPlayerMP player = (EntityPlayerMP) getControllingPassenger();
                    float utilization = getFuelUtilization();
                    if (utilization > 0 && isFuelLow()) {
                        if (lastFuelState != FuelState.LOW) {
                            sendMessage(player, new TextComponentTranslation("immersive_aircraft." + getFuelType() + ".low"));
                            lastFuelState = FuelState.LOW;
                        }
                    } else if (utilization > 0) {
                        lastFuelState = FuelState.FUELED;
                    } else {
                        if (lastFuelState != FuelState.EMPTY) {
                            sendMessage(player, new TextComponentTranslation("immersive_aircraft." + getFuelType() + "."
                                    + (lastFuelState == FuelState.FUELED ? "out" : "none")));
                            lastFuelState = FuelState.EMPTY;
                        }
                    }
                }
            }
        } else {
            lastFuelState = FuelState.NEVER;
        }

        mainWarning = Math.max(0, mainWarning - 1);
        mslWarning = Math.max(0, mslWarning - 1);
        for (Cautions caution : Cautions.values()) {
            cautions.put(caution, Math.max(0, cautions.get(caution) - 1));
        }

        handleWarnings();
    }

    private void handleWarnings() {
        // Detects sea level (1.12.2 worlds have min Y = 0).
        double altRate = getSpeedVector().y * 10.0d;

        if (getEnginePower() >= 0.5 && altRate < -2 && posY + altRate * 3 < world.getSeaLevel()) {
            cautions.put(Cautions.PULL_UP, 40);
        }

        if (posY < 0) {
            cautions.put(Cautions.VOID, 10);
            mainWarning = 6;
        }

        if (getHealth() * 100 < 20) {
            cautions.put(Cautions.DAMAGED, 10);
            mainWarning = 6;
        }
    }

    public float consumeFuel(float consumption) {
        while (consumption > 0 && (consumption >= 1 || rand.nextFloat() < consumption)) {
            for (int i = 0; i < fuel.length; i++) {
                if (fuel[i] > 0) {
                    fuel[i]--;
                }
            }
            consumption--;
        }
        return consumption;
    }

    public float getPropellerSpeed() {
        return getEnginePower();
    }

    public boolean isFuelLow() {
        if (!Config.getInstance().burnFuelInCreative && isPilotCreative()) {
            return false;
        }

        if (world.isRemote) {
            return this.dataManager.get(LOW_ON_FUEL);
        } else {
            boolean low = true;
            for (int i : fuel) {
                if (i > LOW_FUEL) {
                    low = false;
                    break;
                }
            }
            this.dataManager.set(LOW_ON_FUEL, low);
            return low;
        }
    }

    public String getFuelType() {
        return "fuel";
    }

    public float getFuelConsumption() {
        return getEngineTarget() * getProperties().get(VehicleStat.FUEL) * Config.getInstance().fuelConsumption;
    }

    private void refuel(int i) {
        List<SlotDescription> slots = getInventoryDescription().getSlots(VehicleInventoryDescription.BOILER);
        while (fuel[i] <= TARGET_FUEL && i < slots.size()) {
            int slot = slots.get(i).index();
            ItemStack stack = getInventory().getStackInSlot(slot);
            int time = Utils.getItemFuelTime(stack);
            if (time > 0) {
                ItemStack remainingItem = CobaltFuelRegistry.INSTANCE.getCraftingRemainingItem(stack);
                stack.shrink(1);
                if (stack.isEmpty()) {
                    getInventory().setInventorySlotContents(slot, remainingItem);
                }
            } else {
                time = CobaltFuelRegistry.INSTANCE.refuelFluid(getInventory(), slot);
            }
            if (time <= 0) {
                break;
            }
            fuel[i] += time;

            if (getControllingPassenger() instanceof EntityPlayerMP) {
                AircraftStats.award((EntityPlayerMP) getControllingPassenger(), AircraftStats.FUEL_BURNED, time);
            }
        }
    }

    private void refuel() {
        for (int i = 0; i < fuel.length; i++) {
            refuel(i);
        }
    }

    public float getEnginePower() {
        return (float) (enginePower.getSmooth() * Math.sqrt(getFuelUtilization()));
    }

    public float getEngineTarget() {
        return this.dataManager.get(ENGINE);
    }

    public void setEngineTarget(float engineTarget) {
        if (getFuelUtilization() > 0 || engineTarget == 0) {
            if (world.isRemote) {
                if (isControlledByLocalInstance() && getEngineTarget() != engineTarget) {
                    NetworkHandler.sendToServer(new EnginePowerMessage(engineTarget));
                }
                if (getFuelUtilization() > 0 && getEngineTarget() == 0.0 && engineTarget > 0) {
                    world.playSound(posX, posY + height * 0.5, posZ, getEngineStartSound(), getSoundCategory(),
                            1.5f, getEnginePitch(), false);
                }
            }
            this.dataManager.set(ENGINE, engineTarget);
        }
    }

    public float getFuelUtilization() {
        if (Config.getInstance().fuelConsumption == 0) {
            return 1.0f;
        }
        if (!Config.getInstance().burnFuelInCreative && isPilotCreative()) {
            return 1.0f;
        }
        if (fuel.length == 0) {
            return 1.0f;
        }
        if (world.isRemote) {
            return this.dataManager.get(UTILIZATION);
        } else {
            int running = 0;
            for (int i : fuel) {
                if (i > 0) {
                    running++;
                }
            }
            float utilization = (float) running / fuel.length * (isFuelLow() ? 0.75f : 1.0f);
            this.dataManager.set(UTILIZATION, utilization);
            return utilization;
        }
    }

    public void emitSmokeParticle(float x, float y, float z, float nx, float ny, float nz) {
        // 1.12.2 WorldClient.tickEntities already limits ticking to loaded entities, so
        // upstream's camera-range gate is redundant here and silently suppressed smoke
        // whenever the player stood >32 blocks from a damaged/running biplane.
        if (!world.isRemote) {
            return;
        }

        Matrix4f transform = getVehicleTransform();
        Matrix3f normalTransform = getVehicleNormalTransform();

        float power = getEnginePower();
        float health = getHealth();
        float damage = Math.max(0.0f, 1.0f - health);
        boolean critical = health <= SMOKE_CRITICAL_HEALTH;
        boolean damaged = health <= SMOKE_START_HEALTH;
        // A pristine plane with the engine off never smokes.
        if (power <= 0.05f && !damaged) {
            smokeSpawnCredit = 0.0f;
            return;
        }

        // Paced, randomized spawn timing: base puffs/tick with a 0.35..1.65
        // per-tick jitter so gaps and bursts vary organically instead of a
        // fixed dense stream. Damage smoke starts at <=70% health and thickens
        // toward <=20%, where smoke is guaranteed but still sparse.
        float rate = 0.0f;
        if (damaged) {
            float severity = (SMOKE_START_HEALTH - health) / (SMOKE_START_HEALTH - SMOKE_CRITICAL_HEALTH);
            rate = critical ? 0.65f : 0.10f + 0.35f * MathHelper.clamp(severity, 0.0f, 1.0f);
        } else {
            rate = 0.10f + 0.16f * engineSpinUpStrength;
        }
        smokeSpawnCredit = Math.min(2.0f, smokeSpawnCredit + rate * (0.35f + 1.30f * rand.nextFloat()));
        if (smokeSpawnCredit < 1.0f) {
            return;
        }
        smokeSpawnCredit -= 1.0f;

        Vector4f p = transformPosition(transform, x, y, z);
        Vector3f vel = transformVector(normalTransform, nx, ny, nz);
        Vec3d velocity = new Vec3d(motionX, motionY, motionZ);
        float scale = (critical ? 2.6f : 1.9f) + damage * 1.4f;
        float darkness = 0.92f - damage * 0.10f;
        double jitter = 0.06d;
        Main.engineSmokeEmitter.spawn(world,
                p.x + (rand.nextDouble() - 0.5d) * 0.12d,
                p.y + (rand.nextDouble() - 0.5d) * 0.12d,
                p.z + (rand.nextDouble() - 0.5d) * 0.12d,
                vel.x + velocity.x + (rand.nextDouble() - 0.5d) * jitter,
                vel.y + velocity.y + (rand.nextDouble() - 0.5d) * jitter * 0.5d,
                vel.z + velocity.z + (rand.nextDouble() - 0.5d) * jitter,
                scale, darkness);
    }

    @Override
    protected void writeEntityToNBT(NBTTagCompound tag) {
        super.writeEntityToNBT(tag);
        for (int i = 0; i < fuel.length; i++) {
            tag.setInteger("Fuel" + i, fuel[i]);
        }
    }

    @Override
    protected void readEntityFromNBT(NBTTagCompound tag) {
        super.readEntityFromNBT(tag);
        for (int i = 0; i < fuel.length; i++) {
            fuel[i] = tag.getInteger("Fuel" + i);
        }
    }

    @Override
    public void setAnimationVariables(float tickDelta) {
        super.setAnimationVariables(tickDelta);
        BBAnimationVariables.set("engine_rotation", engineRotation.getSmooth(tickDelta));
    }
}
