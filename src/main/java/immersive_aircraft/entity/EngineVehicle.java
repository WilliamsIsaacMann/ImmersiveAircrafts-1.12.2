package immersive_aircraft.entity;

import immersive_aircraft.AircraftStats;
import immersive_aircraft.Sounds;
import immersive_aircraft.cobalt.network.NetworkHandler;
import immersive_aircraft.cobalt.registration.CobaltFuelRegistry;
import immersive_aircraft.config.Config;
import immersive_aircraft.entity.inventory.VehicleInventoryDescription;
import immersive_aircraft.entity.inventory.slots.SlotDescription;
import immersive_aircraft.entity.misc.DamagePerformance;
import immersive_aircraft.entity.misc.EngineFailureLogic;
import immersive_aircraft.entity.misc.EngineStartLogic;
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
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.world.World;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.util.EnumMap;
import java.util.List;

/**
 * Simulated engine behavior, ported from upstream EngineVehicle.
 */
public abstract class EngineVehicle extends InventoryVehicleEntity {
    private static final Logger LOGGER = LogManager.getLogger("immersive_aircraft");

    protected static final DataParameter<Float> ENGINE = EntityDataManager.createKey(EngineVehicle.class, DataSerializers.FLOAT);
    private static final DataParameter<Float> UTILIZATION = EntityDataManager.createKey(EngineVehicle.class, DataSerializers.FLOAT);
    private static final DataParameter<Boolean> LOW_ON_FUEL = EntityDataManager.createKey(EngineVehicle.class, DataSerializers.BOOLEAN);

    public final InterpolatedFloat engineRotation = new InterpolatedFloat();
    public final InterpolatedFloat enginePower = new InterpolatedFloat(20.0f);
    public float engineSpinUpStrength = 0.0f;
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

    /** 1-based count of engine start attempts in the current start cycle (server only). */
    private int startAttempts;
    /** Remaining ticks before a failed start cuts the engine (server only). */
    private int stallCountdown;
    /** True while a successful start is running (server only). */
    private boolean engineRunning;
    /** Ticks since the last 20-second damaged-engine failure roll (server only). */
    private int engineFailureTicks;
    /** After a random power cut, true until the pilot releases and re-enables the engine. */
    private boolean engineCutAwaitingRelease;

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

        enginePower.setSteps(getEngineReactionSpeed() / getProperties().get(VehicleStat.ACCELERATION)
                * DamagePerformance.startupDelayFactor(getHealth()));

        if (!world.isRemote) {
            // Damaged engines can fail to catch: the propeller spins up and the plane flies
            // briefly, then the engine stalls. The second attempt has a 95% chance and the
            // third always succeeds; a successful run that is shut off starts a fresh cycle.
            if (getEngineTarget() > 0.0f && stallCountdown <= 0 && !engineRunning) {
                startAttempts++;
                float chance = EngineStartLogic.chanceOfSuccess(startAttempts, getHealth());
                if (rand.nextFloat() < chance) {
                    engineRunning = true;
                    LOGGER.info("[immersive_aircraft] engine start succeeded: attempt={} health={}",
                            startAttempts, getHealth());
                } else {
                    stallCountdown = EngineStartLogic.stallTicks(getHealth());
                    LOGGER.info("[immersive_aircraft] engine start failed: attempt={} health={} stallIn={}ticks",
                            startAttempts, getHealth(), stallCountdown);
                }
            }
            if (stallCountdown > 0) {
                stallCountdown--;
                if (stallCountdown == 0) {
                    setEngineTarget(0.0f);
                    enginePower.reset(0.0f);
                    engineRunning = false;
                    LOGGER.info("[immersive_aircraft] engine stalled: attempt={} health={} "
                                    + "retry allowed (next attempt {} success chance)",
                            startAttempts, getHealth(),
                            EngineStartLogic.chanceOfSuccess(startAttempts + 1, getHealth()));
                }
            }
            if (engineRunning && getEngineTarget() <= 0.0f && stallCountdown <= 0) {
                engineRunning = false;
                startAttempts = 0;
            }

            // Broken planes can lose engine power at random once every 20 seconds.
            // The chance rises from 70% at the damage onset to 95% on a wreck; the
            // engine stays dead until the pilot lets off the throttle and re-enables it.
            if (engineRunning && getHealth() < DamagePerformance.DAMAGE_TOLERANCE) {
                if (++engineFailureTicks >= EngineFailureLogic.FAILURE_INTERVAL_TICKS) {
                    engineFailureTicks = 0;
                    float chance = EngineFailureLogic.failureChance(getHealth());
                    if (rand.nextFloat() < chance) {
                        setEngineTarget(0.0f);
                        enginePower.reset(0.0f);
                        engineRunning = false;
                        startAttempts = 0;
                        stallCountdown = 0;
                        engineCutAwaitingRelease = true;
                        LOGGER.info("[immersive_aircraft] damaged engine power lost: health={} chance={} "
                                + "pilot must re-enable", getHealth(), chance);
                    }
                }
            } else {
                engineFailureTicks = 0;
            }
        }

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
        return getEnginePower() * DamagePerformance.propellerFactor(getHealth());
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
        // After a random damaged-engine power cut, ignore held throttle until the pilot
        // actually releases the throttle and re-enables the engine themselves.
        if (!world.isRemote && engineCutAwaitingRelease) {
            if (engineTarget <= 0.0f) {
                engineCutAwaitingRelease = false;
            } else {
                return;
            }
        }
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
        // 1.12.2 already ticks only loaded entities; no extra square particle range gate.
        if (!world.isRemote) {
            return;
        }

        Matrix4f transform = getVehicleTransform();
        Matrix3f normalTransform = getVehicleNormalTransform();

        float power = getEnginePower();
        Vec3d velocity = new Vec3d(motionX, motionY, motionZ);
        if (power > 0.05) {
            for (int i = 0; i < 1 + engineSpinUpStrength * 4; i++) {
                Vector4f p = transformPosition(transform, x, y, z);
                Vector3f vel = transformVector(normalTransform, nx, ny, nz);
                if (rand.nextFloat() < engineSpinUpStrength * 0.1) {
                    vel.mul(0.5f);
                    world.spawnParticle(EnumParticleTypes.FLAME, p.x, p.y, p.z,
                            vel.x + velocity.x, vel.y + velocity.y, vel.z + velocity.z);
                } else {
                    world.spawnParticle(EnumParticleTypes.SMOKE_NORMAL, p.x, p.y, p.z,
                            vel.x + velocity.x, vel.y + velocity.y, vel.z + velocity.z);
                }
            }
        }

        // Damage smoke scales with 1 - health and keeps smoking even with the engine off.
        int damagePuffs = MathHelper.floor((1.0f - getHealth()) * 5.0f);
        for (int i = 0; i < damagePuffs; i++) {
            Vector4f p = transformPosition(transform, x, y, z);
            Vector3f vel = transformVector(normalTransform, nx, ny, nz);
            float jitter = 0.35f + rand.nextFloat() * 0.45f;
            world.spawnParticle(EnumParticleTypes.SMOKE_NORMAL,
                    p.x + (rand.nextFloat() - 0.5f) * 0.15f,
                    p.y + (rand.nextFloat() - 0.5f) * 0.15f,
                    p.z + (rand.nextFloat() - 0.5f) * 0.15f,
                    vel.x * jitter + velocity.x + (rand.nextFloat() - 0.5f) * 0.08f,
                    vel.y * jitter + velocity.y + rand.nextFloat() * 0.05f,
                    vel.z * jitter + velocity.z + (rand.nextFloat() - 0.5f) * 0.08f);
        }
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
