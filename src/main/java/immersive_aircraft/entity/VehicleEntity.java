package immersive_aircraft.entity;

import com.google.common.collect.Lists;
import immersive_aircraft.AircraftStats;
import immersive_aircraft.Main;
import immersive_aircraft.Sounds;
import immersive_aircraft.cobalt.network.NetworkHandler;
import immersive_aircraft.config.Config;
import immersive_aircraft.data.VehicleDataLoader;
import immersive_aircraft.entity.misc.BoundingBoxDescriptor;
import immersive_aircraft.entity.misc.PassengerPositionDescriptor;
import immersive_aircraft.entity.misc.VehicleData;
import immersive_aircraft.network.c2s.CollisionMessage;
import immersive_aircraft.network.c2s.CommandMessage;
import immersive_aircraft.network.c2s.PilotInputMessage;
import immersive_aircraft.resources.bbmodel.BBAnimationVariables;
import immersive_aircraft.util.InterpolatedFloat;
import immersive_aircraft.util.math.Axis;
import immersive_aircraft.util.math.Matrix3f;
import immersive_aircraft.util.math.Matrix4f;
import immersive_aircraft.util.math.Vector3f;
import immersive_aircraft.util.math.Vector4f;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.MoverType;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Items;
import net.minecraft.init.SoundEvents;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTBase;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.network.datasync.DataParameter;
import net.minecraft.network.datasync.DataSerializers;
import net.minecraft.network.datasync.EntityDataManager;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EnumActionResult;
import net.minecraft.util.EnumHand;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.util.text.TextFormatting;
import net.minecraft.world.World;
import net.minecraftforge.common.util.Constants;
import net.minecraftforge.fml.common.ObfuscationReflectionHelper;
import net.minecraftforge.fml.common.registry.EntityEntry;
import net.minecraftforge.fml.common.registry.EntityRegistry;
import net.minecraftforge.fml.relauncher.ReflectionHelper;

import javax.annotation.Nullable;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Abstract vehicle, ported from upstream 1.21.1 VehicleEntity.
 * Handles seats, pilot input sync, tick, collisions, passengers, damage, drops,
 * shapes, speed sampling, and the 1.12.2 equivalents of JOML transforms.
 */
public abstract class VehicleEntity extends Entity {
    public final ResourceLocation identifier;

    private static final DataParameter<Float> DATA_HEALTH = EntityDataManager.createKey(VehicleEntity.class, DataSerializers.FLOAT);
    private static final DataParameter<NBTTagCompound> SEAT_ASSIGNMENTS = EntityDataManager.createKey(VehicleEntity.class, DataSerializers.COMPOUND_TAG);
    private static final DataParameter<Float> PILOT_INPUT_X = EntityDataManager.createKey(VehicleEntity.class, DataSerializers.FLOAT);
    private static final DataParameter<Float> PILOT_INPUT_Y = EntityDataManager.createKey(VehicleEntity.class, DataSerializers.FLOAT);
    private static final DataParameter<Float> PILOT_INPUT_Z = EntityDataManager.createKey(VehicleEntity.class, DataSerializers.FLOAT);

    private static final int PILOT_INPUT_SEND_INTERVAL = 10;
    private static final int PILOT_INPUT_TIMEOUT = 30;

    protected static final DataParameter<Integer> BOOST = EntityDataManager.createKey(VehicleEntity.class, DataSerializers.VARINT);

    protected final boolean canExplodeOnCrash;

    protected int interpolationSteps;
    protected int lastTriedToExit;

    protected double x;
    protected double y;
    protected double z;

    protected double serverYRot;
    protected double serverXRot;

    protected float movementX;
    protected float movementY;
    protected float movementZ;

    private PilotInput localPilotInput = PilotInput.NONE;
    private PilotInput lastSentPilotInput;
    private int lastPilotInputSendTick;
    private UUID inputPilot;
    private long lastPilotInputReceiveTime;

    public final InterpolatedFloat pressingInterpolatedX;
    public final InterpolatedFloat pressingInterpolatedY;
    public final InterpolatedFloat pressingInterpolatedZ;

    public float roll;
    public float prevRoll;

    public double lastX;
    public double lastY;
    public double lastZ;
    public double secondLastX;
    public double secondLastY;
    public double secondLastZ;

    public boolean adaptPlayerRotation = true;
    private int drowning;
    private int inFireDamageCooldown;

    private Entity previousPilot;
    private int previousSeatCapacity = -1;
    private boolean seatsNeedReconciliation;

    private int hurtDir;
    private int hurtTime;
    private float damageTaken;

    public VehicleEntity(World world, boolean canExplodeOnCrash) {
        super(world);
        this.canExplodeOnCrash = canExplodeOnCrash;
        setSize(1.75f, 0.85f);
        this.stepHeight = 0.55f;
        this.setNoGravity(true);
        this.forceSpawn = true;

        pressingInterpolatedX = new InterpolatedFloat(getInputInterpolationSteps());
        pressingInterpolatedY = new InterpolatedFloat(getInputInterpolationSteps());
        pressingInterpolatedZ = new InterpolatedFloat(getInputInterpolationSteps());

        this.identifier = resolveIdentifier();
    }

    private ResourceLocation resolveIdentifier() {
        EntityEntry entry = EntityRegistry.getEntry(getClass());
        return entry != null && entry.getRegistryName() != null ? entry.getRegistryName() : Main.locate("biplane");
    }

    /** 1.12.2 action-bar delivery, matching upstream displayClientMessage(component, true). */
    public static void sendMessage(EntityPlayer player, ITextComponent component) {
        if (player == null) return;
        player.sendStatusMessage(component, true);
    }

    @Override
    protected void entityInit() {
        this.dataManager.register(DATA_HEALTH, 1.0f);
        this.dataManager.register(BOOST, 0);
        this.dataManager.register(SEAT_ASSIGNMENTS, new NBTTagCompound());
        this.dataManager.register(PILOT_INPUT_X, 0.0f);
        this.dataManager.register(PILOT_INPUT_Y, 0.0f);
        this.dataManager.register(PILOT_INPUT_Z, 0.0f);
    }

    @Override
    public void onUpdate() {
        super.onUpdate();
        tick();
    }

    public float getRoll() {
        return roll;
    }

    public float getRoll(float tickDelta) {
        return prevRoll + tickDelta * (getRoll() - prevRoll);
    }

    public void setXRot(float pitch) {
        float loops = (float) (Math.floor((pitch + 180f) / 360f) * 360f);
        pitch -= loops;
        this.prevRotationPitch -= loops;
        this.rotationPitch = pitch;
    }

    public void setYRot(float yaw) {
        this.rotationYaw = yaw;
    }

    public void setZRot(float rot) {
        roll = rot;
    }

    public float getViewYRot(float tickDelta) {
        return this.prevRotationYaw + MathHelper.wrapDegrees(this.rotationYaw - this.prevRotationYaw) * tickDelta;
    }

    public float getViewXRot(float tickDelta) {
        float diff = this.rotationPitch - this.prevRotationPitch;
        return this.prevRotationPitch + diff * tickDelta;
    }

    /** 1.12.2 gravity constant; AirplaneEntity overrides it with lift-reduced gravity. */
    protected double getGravity() {
        return 0.04d;
    }

    protected float getInputInterpolationSteps() {
        return 10;
    }

    public void boost() {
        boost(100);
    }

    public void boost(int ticks) {
        this.dataManager.set(BOOST, ticks);
    }

    protected void applyBoost() {
    }

    public boolean canBoost() {
        return false;
    }

    public int getBoost() {
        return this.dataManager.get(BOOST);
    }

    public VehicleData getVehicleData() {
        return VehicleDataLoader.get(identifier);
    }

    public int getPassengerSpace() {
        return getVehicleData().getPassengerPositions().size();
    }

    @Nullable
    public PassengerPositionDescriptor getPassengerPosition(Entity passenger) {
        int layoutSize = 0;
        for (Entity rider : getPassengers()) {
            layoutSize = Math.max(layoutSize, getSeatIndex(rider) + 1);
        }
        return getVehicleData().getPassengerPosition(layoutSize, getSeatIndex(passenger));
    }

    public int getSeatIndex(Entity passenger) {
        if (!isPassenger(passenger)) return -1;

        NBTTagCompound seats = this.dataManager.get(SEAT_ASSIGNMENTS);
        String key = passenger.getUniqueID().toString();
        if (!seats.hasKey(key, Constants.NBT.TAG_INT)) return -1;

        int seat = seats.getInteger(key);
        return seat >= 0 && seat < getPassengerSpace() ? seat : -1;
    }

    @Nullable
    public Entity getPassengerInSeat(int seatIndex) {
        if (seatIndex < 0 || seatIndex >= getPassengerSpace()) return null;

        for (Entity passenger : getPassengers()) {
            if (getSeatIndex(passenger) == seatIndex) {
                return passenger;
            }
        }
        return null;
    }

    public boolean changeSeat(EntityPlayer player, int targetSeat) {
        if (world.isRemote || player.getRidingEntity() != this || targetSeat < 0 || targetSeat >= getPassengerSpace()) {
            return false;
        }

        int currentSeat = getSeatIndex(player);
        if (currentSeat < 0 || currentSeat == targetSeat) return false;

        Entity occupant = getPassengerInSeat(targetSeat);
        NBTTagCompound seats = this.dataManager.get(SEAT_ASSIGNMENTS).copy();
        seats.setInteger(player.getUniqueID().toString(), targetSeat);
        if (occupant != null) {
            seats.setInteger(occupant.getUniqueID().toString(), currentSeat);
        }
        this.dataManager.set(SEAT_ASSIGNMENTS, seats);

        validatePilotInput();

        sendMessage(player, new TextComponentTranslation("immersive_aircraft.seat_selected", targetSeat + 1));
        if (occupant instanceof EntityPlayer) {
            sendMessage((EntityPlayer) occupant, new TextComponentTranslation("immersive_aircraft.seat_selected", currentSeat + 1));
        }
        return true;
    }

    @Override
    protected void addPassenger(Entity passenger) {
        super.addPassenger(passenger);
        if (world.isRemote || getSeatIndex(passenger) >= 0) return;

        NBTTagCompound seats = this.dataManager.get(SEAT_ASSIGNMENTS).copy();
        Set<Integer> occupiedSeats = new HashSet<>();
        for (String key : seats.getKeySet()) {
            NBTBase tag = seats.getTag(key);
            if (tag != null && tag.getId() == Constants.NBT.TAG_INT) {
                occupiedSeats.add(seats.getInteger(key));
            }
        }

        int seat = findFreeSeat(passenger, occupiedSeats);
        if (seat >= 0) {
            seats.setInteger(passenger.getUniqueID().toString(), seat);
            this.dataManager.set(SEAT_ASSIGNMENTS, seats);
        } else {
            seatsNeedReconciliation = true;
        }
    }

    @Override
    protected void removePassenger(Entity passenger) {
        super.removePassenger(passenger);
        // Vanilla Entity.removePassenger sets the passenger's rideCooldown to 60 ticks (3 s).
        // Our dismount command drops the player right beside the plane, so an immediate
        // right-click remount silently failed in Entity.startRiding -> canBeRidden (cooldown > 0).
        // Clear the vanilla remount cooldown for our vehicles so the pilot can re-sit at once.
        clearRideCooldown(passenger);

        if (passenger instanceof EntityPlayer && ((EntityPlayer) passenger).isUser()) {
            localPilotInput = PilotInput.NONE;
            lastSentPilotInput = null;
        }

        if (world.isRemote) return;

        NBTTagCompound seats = this.dataManager.get(SEAT_ASSIGNMENTS).copy();
        seats.removeTag(passenger.getUniqueID().toString());
        this.dataManager.set(SEAT_ASSIGNMENTS, seats);
        validatePilotInput();
    }

    /** Clears vanilla's 60-tick rideCooldown set by Entity.removePassenger on dismount. */
    private static void clearRideCooldown(Entity passenger) {
        if (passenger == null) {
            return;
        }
        try {
            Field field;
            try {
                // SRG name of Entity.rideCooldown (field_184245_j); Forge remaps it in dev.
                field = ObfuscationReflectionHelper.findField(Entity.class, "field_184245_j");
            } catch (Throwable remapFailure) {
                field = ReflectionHelper.findField(Entity.class, "rideCooldown", "field_184245_j");
            }
            field.setAccessible(true);
            field.setInt(passenger, 0);
        } catch (Throwable t) {
            Main.LOGGER.warn("[immersive_aircraft] failed to clear rideCooldown after dismount: {}", t.toString());
        }
    }

    private void reconcilePassengerSeats() {
        NBTTagCompound seats = new NBTTagCompound();
        Set<Integer> occupiedSeats = new HashSet<>();
        for (Entity passenger : getPassengers()) {
            int seat = getSeatIndex(passenger);
            if (seat >= 0 && occupiedSeats.add(seat)) {
                seats.setInteger(passenger.getUniqueID().toString(), seat);
            }
        }

        for (Entity passenger : getPassengers()) {
            String key = passenger.getUniqueID().toString();
            if (seats.hasKey(key, Constants.NBT.TAG_INT)) continue;

            int seat = findFreeSeat(passenger, occupiedSeats);
            if (seat >= 0) {
                occupiedSeats.add(seat);
                seats.setInteger(key, seat);
            }
        }
        this.dataManager.set(SEAT_ASSIGNMENTS, seats);
    }

    private int findFreeSeat(Entity passenger, Set<Integer> occupiedSeats) {
        int firstSeat = passenger instanceof EntityPlayer ? 0 : 1;
        for (int seat = firstSeat; seat < getPassengerSpace(); seat++) {
            if (!occupiedSeats.contains(seat)) {
                return seat;
            }
        }
        return getPassengerSpace() > 0 && !occupiedSeats.contains(0) ? 0 : -1;
    }

    @Override
    public boolean canBeCollidedWith() {
        return true;
    }

    @Override
    public boolean canBePushed() {
        return true;
    }

    @Override
    public AxisAlignedBB getCollisionBox(Entity entityIn) {
        return null;
    }

    @Override
    public AxisAlignedBB getCollisionBoundingBox() {
        return null;
    }

    @Override
    public boolean attackEntityFrom(DamageSource source, float amount) {
        if (isEntityInvulnerable(source)) {
            return false;
        }
        if (this.isDead) {
            return true;
        }

        if (source.isFireDamage()) {
            float resistance = MathHelper.clamp(getFireResistance(), 0.0f, 1.0f);
            amount *= 1.0f - resistance;
            if (amount <= 0.0f) {
                return false;
            }
        }

        if (world.isRemote) {
            return true;
        }

        if (source == DamageSource.IN_FIRE) {
            if (inFireDamageCooldown > 0) {
                return false;
            }
            inFireDamageCooldown = 10;
        }

        // Creative player destroys the vehicle instantly
        if (source.getTrueSource() instanceof EntityPlayer && ((EntityPlayer) source.getTrueSource()).capabilities.isCreativeMode) {
            dropInventory();
            setDead();
            return true;
        }

        // Direct player attacks on an empty vehicle are faster
        if (amount > 0 && source.getTrueSource() instanceof EntityPlayer && getPassengers().isEmpty()
                && source.getImmediateSource() instanceof EntityPlayer) {
            amount = Math.max(5.0f, amount);
        }

        setHurtDir(-getHurtDir());
        setHurtTime(10);

        setDamageTaken((float) (getDamageTaken() + Math.sqrt(amount) * 5.0f / (1.0f + getDamageTaken() * 0.05f)));

        boolean force = !(source.getImmediateSource() instanceof EntityPlayer);
        applyDamage(amount / getDurability() / Config.getInstance().damagePerHealthPoint, force);
        return true;
    }

    @Override
    public void setFire(int seconds) {
        // Vehicles do not catch fire; fire damage is handled via getFireResistance().
    }

    @Override
    protected void setOnFireFromLava() {
        if (ticksExisted % 10 == 0) {
            attackEntityFrom(DamageSource.LAVA, 4.0f);
        }
    }

    private void applyDamage(float amount, boolean force) {
        if (this.isDead || getHealth() <= 0) {
            return;
        }

        float health = getHealth() - amount;
        if (health <= 0) {
            setHealth(0);

            if (!world.isRemote && getControllingPassenger() instanceof EntityPlayer) {
                AircraftStats.award((EntityPlayer) getControllingPassenger(), AircraftStats.CRASHES, 1);
            }

            double ox = posX;
            double oy = posY;
            double oz = posZ;

            setDead();

            if (force && canExplodeOnCrash && Config.getInstance().enableCrashExplosion) {
                immersive_aircraft.cbc.CbcExplosion.detonateCrash(world, this, ox, oy, oz);
            }

            if (world.getGameRules().getBoolean("doEntityDrops") && Config.getInstance().enableDropsForNonPlayer) {
                dropInventory();
                drop();
            }
        } else {
            setHealth(health);

            if (!world.isRemote && getControllingPassenger() instanceof EntityPlayer) {
                AircraftStats.award((EntityPlayer) getControllingPassenger(), AircraftStats.DAMAGE_RECEIVED,
                        MathHelper.floor(amount * 20 + 0.5));
            }
        }
    }

    protected void repair(float amount) {
        setHealth(Math.min(1.0f, getHealth() + amount));
    }

    public float getDurability() {
        return 1.0f;
    }

    public float getFireResistance() {
        return 0.0f;
    }

    protected void drop() {
        if (Config.getInstance().dropAircraft) {
            ItemStack stack = new ItemStack(asItem());
            addItemTag(stack);
            entityDropItem(stack, 0.0f);
        }
    }

    protected void dropInventory() {
    }

    @Override
    protected void doWaterSplashEffect() {
        world.spawnParticle(EnumParticleTypes.WATER_SPLASH,
                posX + rand.nextFloat(), posY + 0.7, posZ + rand.nextFloat(), 0.0, 0.0, 0.0);
        if (rand.nextInt(20) == 0) {
            world.playSound(posX, posY, posZ, getSplashSound(), getSoundCategory(),
                    1.0f, 0.8f + 0.4f * rand.nextFloat(), false);
        }
    }

    public Item asItem() {
        return net.minecraft.init.Items.STICK;
    }

    @Override
    public ItemStack getPickedResult(net.minecraft.util.math.RayTraceResult target) {
        return new ItemStack(asItem());
    }

    @Override
    public void performHurtAnimation() {
        setHurtDir(-getHurtDir());
        setHurtTime(10);
        setDamageTaken(getDamageTaken() * 11.0f);
    }

    public boolean isPickable() {
        return !this.isDead;
    }

    public void lerpTo(double x, double y, double z, float yaw, float pitch, int steps) {
        this.x = x;
        this.y = y;
        this.z = z;
        serverYRot = yaw;
        serverXRot = pitch;
        this.interpolationSteps = 10;
    }

    @Override
    public void setPositionAndRotationDirect(double x, double y, double z, float yaw, float pitch,
                                             int teleportDuration, boolean rotating) {
        if (teleportDuration <= 0) {
            super.setPositionAndRotationDirect(x, y, z, yaw, pitch, teleportDuration, rotating);
            return;
        }
        lerpTo(x, y, z, yaw, pitch, teleportDuration);
    }

    public boolean useAirplaneControls() {
        return false;
    }

    /** Called each entity update after the 1.12.2 base tick. */
    public void tick() {
        if (!world.isRemote && (seatsNeedReconciliation || previousSeatCapacity != getPassengerSpace())) {
            reconcilePassengerSeats();
            previousSeatCapacity = getPassengerSpace();
            seatsNeedReconciliation = false;
        }

        Entity pilot = getControllingPassenger();
        if (!world.isRemote) {
            validatePilotInput();
        }

        if (pilot != previousPilot) {
            if (pilot instanceof EntityPlayer && ((EntityPlayer) pilot).isUser() && interpolationSteps > 0) {
                setPosition(x, y, z);
                setRotation((float) serverYRot, (float) serverXRot);
            }
            setInputs(0, 0, 0);
            pressingInterpolatedX.reset(0);
            pressingInterpolatedY.reset(0);
            pressingInterpolatedZ.reset(0);
            previousPilot = pilot;
        }

        if (ticksExisted % 10 == 0) {
            secondLastX = lastX;
            secondLastY = lastY;
            secondLastZ = lastZ;

            lastX = posX;
            lastY = posY;
            lastZ = posZ;

            if (secondLastX == 0 && secondLastY == 0 && secondLastZ == 0) {
                secondLastX = lastX;
                secondLastY = lastY;
                secondLastZ = lastZ;
            }
        }

        tickPilot();

        if (hurtTime > 0) {
            hurtTime--;
        }
        if (damageTaken > 0.0f) {
            damageTaken -= 1.0f;
        }
        if (inFireDamageCooldown > 0) {
            inFireDamageCooldown--;
        }

        handleClientSync();

        int boostTicks = getBoost();
        if (boostTicks > 0) {
            this.dataManager.set(BOOST, boostTicks - 1);
        }

        if (isControlledByLocalInstance()) {
            updateVelocity();

            if (boostTicks > 0) {
                applyBoost();
            }

            updateController();

            move(MoverType.SELF, motionX, motionY, motionZ);
        }

        doBlockCollisions();

        // Auto enter
        List<Entity> nearby = world.getEntitiesWithinAABBExcludingEntity(this,
                getEntityBoundingBox().expand(0.2f, -0.01f, 0.2f));
        if (!nearby.isEmpty()) {
            boolean allow = !world.isRemote && !(getControllingPassenger() instanceof EntityPlayer);
            for (Entity entity : nearby) {
                if (entity.isPassenger(this)) continue;
                if (allow && !entity.isRiding() && entity.width < this.width
                        && entity instanceof EntityLivingBase && canAutoEnter(entity)) {
                    entity.startRiding(this);
                }
            }
        }

        if (isControlledByLocalInstance()) {
            pressingInterpolatedX.update(movementX);
            pressingInterpolatedY.update(movementY);
            pressingInterpolatedZ.update(movementZ);
        }

        tickDamageParticles();

        if (!world.isRemote) {
            int t = Config.getInstance().regenerateHealthEveryNTicks;
            if (t > 0 && world.getTotalWorldTime() % t == 0) {
                repair(0.05f / getDurability());
            }
        }

        if (!world.isRemote && getControllingPassenger() instanceof EntityPlayer) {
            double dist = getSpeedVector().length() * 100.0;
            EntityPlayer player = (EntityPlayer) getControllingPassenger();
            AircraftStats.award(player, AircraftStats.DISTANCE_TOTAL, MathHelper.floor(dist + 0.5));
            AircraftStats.award(player, AircraftStats.TIME_IN_AIRCRAFT, 1);
        }
    }

    private boolean canAutoEnter(Entity entity) {
        ResourceLocation id = EntityRegistry.getEntry(entity.getClass()) != null
                ? EntityRegistry.getEntry(entity.getClass()).getRegistryName() : null;
        if (id == null) return false;
        String key = id.toString();
        if (Config.getInstance().canEnter.containsKey(key)) {
            return Config.getInstance().canEnter.get(key);
        }
        return Config.getInstance().defaultCanEnter;
    }

    private void tickDamageParticles() {
        if (world.isRemote && rand.nextFloat() > getHealth()) {
            List<AxisAlignedBB> shapes = getShapes();
            AxisAlignedBB shape = shapes.get(rand.nextInt(shapes.size()));
            Vec3d center = shape.getCenter();
            double px = center.x + (shape.maxX - shape.minX) * (rand.nextDouble() - 0.5) * 1.5;
            double py = center.y + (shape.maxY - shape.minY) * (rand.nextDouble() - 0.5) * 1.5;
            double pz = center.z + (shape.maxZ - shape.minZ) * (rand.nextDouble() - 0.5) * 1.5;

            Vec3d speed = getSpeedVector();
            // More damage produces more vanilla smoke puffs from the broken airframe.
            int puffs = 1 + MathHelper.floor((1.0f - getHealth()) * 6.0f);
            for (int i = 0; i < puffs; i++) {
                double jx = (rand.nextDouble() - 0.5) * 0.35;
                double jy = rand.nextDouble() * 0.10;
                double jz = (rand.nextDouble() - 0.5) * 0.35;
                world.spawnParticle(EnumParticleTypes.SMOKE_NORMAL,
                        px + jx, py + jy, pz + jz,
                        speed.x + (rand.nextDouble() - 0.5) * 0.05,
                        speed.y + rand.nextDouble() * 0.04,
                        speed.z + (rand.nextDouble() - 0.5) * 0.05);
            }
            if (getHealth() < 0.5) {
                world.spawnParticle(EnumParticleTypes.FLAME, px, py, pz, speed.x, speed.y, speed.z);
            }
        }

        if (isInWater() && drowning < 200) {
            drowning++;
            for (AxisAlignedBB shape : getShapes()) {
                Vec3d center = shape.getCenter();
                double px = center.x + (shape.maxX - shape.minX) * (rand.nextDouble() - 0.5) * 1.5;
                double py = center.y + (shape.maxY - shape.minY) * (rand.nextDouble() - 0.5) * 1.5;
                double pz = center.z + (shape.maxZ - shape.minZ) * (rand.nextDouble() - 0.5) * 1.5;
                world.spawnParticle(EnumParticleTypes.WATER_BUBBLE, px, py, pz, 0.0, 0.0, 0.0);
            }
        }
    }

    private void tickPilot() {
        if (world.isRemote) {
            for (Entity entity : getPassengers()) {
                if (entity instanceof EntityPlayer && ((EntityPlayer) entity).isUser()) {
                    EntityPlayer player = (EntityPlayer) entity;
                    if (Main.debouncingGetter.is(Main.Key.DISMOUNT)) {
                        if (onGround || ticksExisted - lastTriedToExit < 20) {
                            NetworkHandler.sendToServer(new CommandMessage(CommandMessage.Key.DISMOUNT,
                                    new Vec3d(motionX, motionY, motionZ)));
                            player.setJumping(false);
                        } else {
                            lastTriedToExit = ticksExisted;
                            sendMessage(player, new TextComponentTranslation("immersive_aircraft.tried_dismount"));
                        }
                    }

                    if (Main.debouncingGetter.is(Main.Key.BOOST)
                            && getControllingPassenger() == player && canBoost()) {
                        NetworkHandler.sendToServer(new CommandMessage(CommandMessage.Key.BOOST,
                                new Vec3d(motionX, motionY, motionZ)));
                        world.playSound(posX, posY, posZ, SoundEvents.ENTITY_FIREWORK_LAUNCH,
                                SoundCategory.NEUTRAL, 1.0f, 1.0f, false);
                    }

                    if (onGround && motionX * motionX + motionY * motionY + motionZ * motionZ < 0.0001
                            && immersive_aircraft.client.VehicleClientInput.shouldShowMountHint(this)) {
                        sendMessage(player, new TextComponentTranslation("mount.onboard",
                                immersive_aircraft.client.VehicleClientInput.getDismountKeyName()));
                    }
                }
            }
        }

        // Controls
        Entity pilot = getControllingPassenger();
        if (world.isRemote && pilot instanceof EntityPlayer && ((EntityPlayer) pilot).isUser()) {
            immersive_aircraft.client.VehicleClientInput.applyControls(this);

            localPilotInput = new PilotInput(movementX, movementY, movementZ);
            if (lastSentPilotInput == null || !localPilotInput.equals(lastSentPilotInput)
                    || ticksExisted - lastPilotInputSendTick >= PILOT_INPUT_SEND_INTERVAL) {
                NetworkHandler.sendToServer(new PilotInputMessage(getEntityId(),
                        localPilotInput.x(), localPilotInput.y(), localPilotInput.z()));
                lastSentPilotInput = localPilotInput;
                lastPilotInputSendTick = ticksExisted;
            }
        } else {
            setInputs(0, 0, 0);
            localPilotInput = PilotInput.NONE;
            lastSentPilotInput = null;
        }
    }

    private void handleClientSync() {
        if (world.isRemote && isControlledByLocalInstance()) {
            interpolationSteps = 0;
        }
        if (interpolationSteps <= 0) {
            return;
        }
        double interpolatedX = posX + (x - posX) / (double) interpolationSteps;
        double interpolatedY = posY + (y - posY) / (double) interpolationSteps;
        double interpolatedZ = posZ + (z - posZ) / (double) interpolationSteps;
        double interpolatedYaw = MathHelper.wrapDegrees((float) serverYRot - rotationYaw);
        setRotation(rotationYaw + (float) interpolatedYaw / (float) interpolationSteps,
                rotationPitch + (float) (serverXRot - (double) rotationPitch) / (float) interpolationSteps);

        setPosition(interpolatedX, interpolatedY, interpolatedZ);
        --interpolationSteps;
    }

    protected void updateVelocity() {
    }

    protected void updateController() {
    }

    @Override
    public void updatePassenger(Entity passenger) {
        if (!isPassenger(passenger)) {
            return;
        }

        PassengerPositionDescriptor passengerPosition = getPassengerPosition(passenger);
        if (passengerPosition == null) return;

        Matrix4f transform = getVehicleTransform();
        float px = passengerPosition.x();
        float py = passengerPosition.y();
        float pz = passengerPosition.z();

        // Upstream positionRider subtracts passenger.getVehicleAttachmentPoint(this):
        // (0, 0.6, 0) for players, (0, 0, 0) otherwise. 1.12.2's vanilla mounted
        // offsets (getMountedYOffset + getYOffset) are NOT applied by this override,
        // so they must not be mixed in here either.
        py = immersive_aircraft.entity.misc.PassengerSeat.localY(py, passenger instanceof EntityPlayer);

        Vector4f worldPosition = transform.transform(new Vector4f(px, py, pz, 1.0f));
        passenger.setPosition(worldPosition.x, worldPosition.y, worldPosition.z);

        if (adaptPlayerRotation && !(world.isRemote && passenger instanceof EntityPlayer
                && ((EntityPlayer) passenger).isUser()
                && immersive_aircraft.client.VehicleClientInput.isMouseFlightEnabled(this))) {
            passenger.rotationYaw += rotationYaw - prevRotationYaw;
            if (passenger instanceof EntityLivingBase) {
                ((EntityLivingBase) passenger).rotationYawHead += rotationYaw - prevRotationYaw;
            }
        }

        copyEntityData(passenger);
        if (passenger instanceof net.minecraft.entity.passive.EntityAnimal && getPassengers().size() > 2) {
            int angle = passenger.getEntityId() % 2 == 0 ? 90 : 270;
            net.minecraft.entity.passive.EntityAnimal animal = (net.minecraft.entity.passive.EntityAnimal) passenger;
            animal.renderYawOffset += (float) angle;
            animal.rotationYawHead += (float) angle;
        }
    }

    protected Vec3d getDismountOffset(double vehicleWidth, double passengerWidth) {
        double offset = (vehicleWidth + passengerWidth + 1.0E-5d) / 2.0;
        float yaw = rotationYaw + getDismountRotation();
        float dx = -MathHelper.sin(yaw * ((float) Math.PI / 180));
        float dz = MathHelper.cos(yaw * ((float) Math.PI / 180));
        float n = Math.max(Math.abs(dx), Math.abs(dz));
        return new Vec3d((double) dx * offset / (double) n, 0.0, (double) dz * offset / (double) n);
    }

    protected float getDismountRotation() {
        return 90.0f;
    }

    @Override
    public net.minecraft.util.EnumFacing getAdjustedHorizontalFacing() {
        return net.minecraft.util.EnumFacing.fromAngle(rotationYaw + getDismountRotation());
    }

    /** 1.12.2 equivalent of upstream getDismountLocationForPassenger, used by CommandMessage. */
    public Vec3d getDismountLocationForPassenger(EntityLivingBase passenger) {
        double sqrt2 = Math.sqrt(2.0);
        Vec3d offset = getDismountOffset(width * sqrt2, passenger.width * sqrt2);
        double ox = posX + offset.x;
        double oz = posZ + offset.z;
        BlockPos exitPos = new BlockPos(MathHelper.floor(ox), MathHelper.floor(posY), MathHelper.floor(oz));
        BlockPos floorPos = exitPos.down();
        if (world.getBlockState(floorPos).getMaterial() != net.minecraft.block.material.Material.WATER) {
            List<Vec3d> candidates = Lists.newArrayList();
            double exitHeight = getBlockFloorHeight(exitPos);
            if (isValidFloorHeight(exitHeight)) {
                candidates.add(new Vec3d(ox, exitPos.getY() + exitHeight, oz));
            }
            double floorHeight = getBlockFloorHeight(floorPos);
            if (isValidFloorHeight(floorHeight)) {
                candidates.add(new Vec3d(ox, floorPos.getY() + floorHeight, oz));
            }
            if (!candidates.isEmpty()) {
                return candidates.get(0);
            }
        }
        return null;
    }

    private double getBlockFloorHeight(BlockPos pos) {
        IBlockState state = world.getBlockState(pos);
        if (state.getBlock().isAir(state, world, pos)) {
            return 0.0;
        }
        AxisAlignedBB box = state.getCollisionBoundingBox(world, pos);
        return box == null ? Double.NaN : box.maxY;
    }

    private static boolean isValidFloorHeight(double height) {
        return !Double.isNaN(height) && height != Double.NEGATIVE_INFINITY && height <= 1.0;
    }

    public void copyEntityData(Entity entity) {
        PassengerPositionDescriptor passengerPosition = getPassengerPosition(entity);
        float bodyYaw = passengerPosition == null ? 0.0f : passengerPosition.yaw() * (180.0f / (float) Math.PI);
        if (entity instanceof EntityLivingBase) {
            ((EntityLivingBase) entity).renderYawOffset = rotationYaw + bodyYaw;
        }

        if (bodyYaw != 0.0f) return;

        if (world.isRemote && entity instanceof EntityPlayer && ((EntityPlayer) entity).isUser()
                && immersive_aircraft.client.VehicleClientInput.isMouseFlightPiloting(this)) {
            float headYaw = MathHelper.clamp(MathHelper.wrapDegrees(entity.rotationYaw - rotationYaw), -85.0f, 85.0f);
            if (entity instanceof EntityLivingBase) {
                ((EntityLivingBase) entity).rotationYawHead = rotationYaw + headYaw;
            }
            return;
        }

        float f = MathHelper.wrapDegrees(entity.rotationYaw - rotationYaw);
        float g = MathHelper.clamp(f, -105.0f, 105.0f);
        entity.prevRotationYaw += g - f;
        entity.rotationYaw += g - f;
        if (entity instanceof EntityLivingBase) {
            ((EntityLivingBase) entity).rotationYawHead = entity.rotationYaw;
        }
    }

    /** Called by MouseFlight; 1.12.2 Entity has no onPassengerTurned hook. */
    public void onPassengerTurned(Entity passenger) {
        copyEntityData(passenger);
    }

    @Override
    public double getMountedYOffset() {
        return 0.0d;
    }

    @Override
    protected void writeEntityToNBT(NBTTagCompound tag) {
        tag.setFloat("VehicleHealth", getHealth());
        tag.setTag("SeatAssignments", this.dataManager.get(SEAT_ASSIGNMENTS).copy());
    }

    @Override
    protected void readEntityFromNBT(NBTTagCompound tag) {
        NBTTagCompound seats = tag.getCompoundTag("SeatAssignments");
        this.dataManager.set(SEAT_ASSIGNMENTS, seats == null ? new NBTTagCompound() : seats.copy());
        seatsNeedReconciliation = true;
        if (tag.hasKey("VehicleHealth")) {
            setHealth(tag.getFloat("VehicleHealth"));
        }
    }

    public void addItemTag(ItemStack stack) {
        if (hasCustomName()) {
            NBTTagCompound tag = stack.getTagCompound();
            if (tag == null) {
                tag = new NBTTagCompound();
                stack.setTagCompound(tag);
            }
            NBTTagCompound display = tag.getCompoundTag("display");
            display.setString("Name", getCustomNameTag());
            tag.setTag("display", display);
        }
    }

    public void readItemTag(ItemStack stack) {
        NBTTagCompound tag = stack.getTagCompound();
        if (tag != null && tag.hasKey("display", Constants.NBT.TAG_COMPOUND)) {
            NBTTagCompound display = tag.getCompoundTag("display");
            if (display.hasKey("Name", Constants.NBT.TAG_STRING)) {
                setCustomNameTag(display.getString("Name"));
            }
        }
    }

    @Override
    public boolean processInitialInteract(EntityPlayer player, EnumHand hand) {
        return interact(player, hand) != EnumActionResult.PASS;
    }

    public EnumActionResult interact(EntityPlayer player, EnumHand hand) {
        // Iron ingots are the ONLY repair tool: a bare hand, empty hand, or any other
        // item can never restore health. One ingot restores ironIngotRepairAmount
        // (default 25% health, 4 ingots for a full repair) and is consumed once per
        // successful repair; nothing is consumed at full health.
        ItemStack held = player.getHeldItem(hand);
        boolean hasIngot = held.getItem() == Items.IRON_INGOT;
        if (getHealth() < 1.0f && hasIngot
                && (player.isSneaking() || !Config.getInstance().requireShiftForRepair)
                && !isPassenger(player)) {
            if (!world.isRemote) {
                player.addExhaustion(Config.getInstance().repairExhaustion);
                float amount = MathHelper.clamp(Config.getInstance().ironIngotRepairAmount, 0.01f, 1.0f);
                repair(Math.min(amount, 1.0f - getHealth()));
                if (!player.capabilities.isCreativeMode) {
                    held.shrink(1);
                    player.inventoryContainer.detectAndSendChanges();
                }

                ITextComponent component = new TextComponentTranslation("immersive_aircraft.repair",
                        (int) (getHealth() * 100.0f));
                TextFormatting color;
                if (getHealth() < 0.33) {
                    color = TextFormatting.RED;
                } else if (getHealth() < 0.66) {
                    color = TextFormatting.GOLD;
                } else {
                    color = TextFormatting.GREEN;
                }
                component.getStyle().setColor(color);
                sendMessage(player, component);

                world.playSound(null, posX, posY, posZ, Sounds.REPAIR,
                        SoundCategory.NEUTRAL, 1.0f, 0.7f + rand.nextFloat() * 0.2f);
            } else {
                for (AxisAlignedBB shape : getAdditionalShapes()) {
                    for (int i = 0; i < 5; i++) {
                        Vec3d center = shape.getCenter();
                        double px = center.x + (shape.maxX - shape.minX) * (rand.nextDouble() - 0.5) * 1.5;
                        double py = center.y + (shape.maxY - shape.minY) * (rand.nextDouble() - 0.5) * 1.5;
                        double pz = center.z + (shape.maxZ - shape.minZ) * (rand.nextDouble() - 0.5) * 1.5;
                        // Upstream: level().addParticle(ParticleTypes.COMPOSTER, x, y, z, 0, random.nextDouble(), 0)
                        // 1.12.2 equivalent of COMPOSTER is VILLAGER_HAPPY (the green bone-meal sparkle).
                        world.spawnParticle(EnumParticleTypes.VILLAGER_HAPPY, px, py, pz, 0.0, rand.nextDouble(), 0.0);
                    }
                }
            }
            return EnumActionResult.SUCCESS;
        }
        // Do NOT block mounting while holding iron ingots: at full health (or when repair is
        // disabled / requires sneak and the player is not sneaking) right-click must fall
        // through to player.startRiding instead of returning PASS. Round 41's ingot guard made
        // it impossible to right-click back into the plane after exiting while holding the
        // repair material (common right after repairing a damaged plane).
        if (!isValidDimension()) {
            sendMessage(player, new TextComponentTranslation("immersive_aircraft.invalid_dimension"));
            return EnumActionResult.FAIL;
        }
        if (player.isSneaking()) {
            return EnumActionResult.PASS;
        }
        if (!world.isRemote) {
            return player.startRiding(this) ? EnumActionResult.SUCCESS : EnumActionResult.PASS;
        }
        if (isPassenger(player)) {
            return EnumActionResult.PASS;
        }
        return EnumActionResult.SUCCESS;
    }

    @Override
    public void move(MoverType movementType, double dx, double dy, double dz) {
        Vec3d prediction = new Vec3d(posX, posY, posZ).add(dx, dy, dz);
        super.move(movementType, dx, dy, dz);

        if ((collidedVertically || collidedHorizontally) && world.isRemote) {
            double maxPossibleError = Math.sqrt(dx * dx + dy * dy + dz * dz);
            double error = prediction.distanceTo(new Vec3d(posX, posY, posZ));
            if (error <= maxPossibleError) {
                float collision = (float) (error - (collidedVertically ? Math.abs(getGravity()) : 0.0)) - 0.05f;
                if (collision > 0) {
                    float repeat = 1.0f - (getHurtTime() + 1) / 10.0f;
                    if (repeat > 0.0001f) {
                        NetworkHandler.sendToServer(new CollisionMessage(collision * repeat * repeat));
                    }
                }
            }
        }
    }

    @Override
    protected void updateFallState(double y, boolean onGroundIn, IBlockState state, BlockPos pos) {
    }

    public float getHealth() {
        return this.dataManager.get(DATA_HEALTH);
    }

    public void setHealth(float health) {
        this.dataManager.set(DATA_HEALTH, health);
    }

    public int getHurtTime() {
        return hurtTime;
    }

    public void setHurtTime(int time) {
        this.hurtTime = time;
    }

    public int getHurtDir() {
        return hurtDir;
    }

    public void setHurtDir(int dir) {
        this.hurtDir = dir;
    }

    public float getDamageTaken() {
        return damageTaken;
    }

    public void setDamageTaken(float damage) {
        this.damageTaken = damage;
    }

    @Override
    protected boolean canFitPassenger(Entity passenger) {
        if (getPassengers().size() >= getPassengerSpace() || isInWater()) {
            return false;
        }

        int firstSeat = passenger instanceof EntityPlayer ? 0 : 1;
        for (int seat = firstSeat; seat < getPassengerSpace(); seat++) {
            if (getPassengerInSeat(seat) == null) {
                return true;
            }
        }
        return false;
    }

    @Override
    public EntityLivingBase getControllingPassenger() {
        Entity passenger = getPassengerInSeat(0);
        return passenger instanceof EntityLivingBase ? (EntityLivingBase) passenger : null;
    }

    @Nullable
    public Entity getGunner(int offset) {
        Entity gunner = getPassengerInSeat(Math.max(0, getPassengerSpace() - 1 - offset));
        return gunner != null ? gunner : getControllingPassenger();
    }

    /**
     * Matches upstream VehicleEntity.isControlledByLocalInstance():
     * a player pilot only controls the vehicle on the client that owns that
     * local player (local prediction + CPacketVehicleMove), while unmanned
     * vehicles simulate on the logical server (effective AI). This is also
     * vanilla 1.12.2 Entity#canPassengerSteer()'s exact result, which
     * EntityPlayerSP.onUpdate relies on to send CPacketVehicleMove.
     */
    public boolean isControlledByLocalInstance() {
        Entity pilot = getControllingPassenger();
        if (pilot instanceof EntityPlayer) {
            return world.isRemote && ((EntityPlayer) pilot).isUser();
        }
        return !world.isRemote;
    }

    public void setInputs(float x, float y, float z) {
        this.movementX = x;
        this.movementY = y;
        this.movementZ = z;
    }

    public PilotInput getPilotInput() {
        if (world.isRemote) {
            if (getControllingPassenger() instanceof EntityPlayer && ((EntityPlayer) getControllingPassenger()).isUser()) {
                return localPilotInput;
            }
        } else {
            validatePilotInput();
            if (inputPilot == null) return PilotInput.NONE;
        }

        return new PilotInput(this.dataManager.get(PILOT_INPUT_X),
                this.dataManager.get(PILOT_INPUT_Y), this.dataManager.get(PILOT_INPUT_Z));
    }

    public void receivePilotInput(EntityPlayerMP player, float x, float y, float z) {
        if (world.isRemote || player.getRidingEntity() != this || getControllingPassenger() != player
                || player.isDead || !player.isEntityAlive() || player.hasDisconnected()
                || !Float.isFinite(x) || !Float.isFinite(y) || !Float.isFinite(z)) {
            return;
        }

        inputPilot = player.getUniqueID();
        lastPilotInputReceiveTime = world.getTotalWorldTime();
        this.dataManager.set(PILOT_INPUT_X, MathHelper.clamp(x, -1.0f, 1.0f));
        this.dataManager.set(PILOT_INPUT_Y, MathHelper.clamp(y, -1.0f, 1.0f));
        this.dataManager.set(PILOT_INPUT_Z, MathHelper.clamp(z, -1.0f, 1.0f));
    }

    private void validatePilotInput() {
        if (inputPilot == null) return;

        Entity pilot = getControllingPassenger();
        if (!(pilot instanceof EntityPlayerMP) || !inputPilot.equals(pilot.getUniqueID())
                || pilot.getRidingEntity() != this || pilot.isDead || !pilot.isEntityAlive()
                || ((EntityPlayerMP) pilot).hasDisconnected()
                || world.getTotalWorldTime() - lastPilotInputReceiveTime >= PILOT_INPUT_TIMEOUT) {
            inputPilot = null;
            this.dataManager.set(PILOT_INPUT_X, 0.0f);
            this.dataManager.set(PILOT_INPUT_Y, 0.0f);
            this.dataManager.set(PILOT_INPUT_Z, 0.0f);
        }
    }

    public boolean canTurnOnEngine(Entity pilot) {
        return pilot instanceof EntityPlayer;
    }

    public boolean isWithinParticleRange() {
        return Main.cameraGetter.getPosition().squareDistanceTo(new Vec3d(posX, posY, posZ)) < 1024;
    }

    protected Vector4f transformPosition(Matrix4f transform, float x, float y, float z) {
        return transform.transform(new Vector4f(x, y, z, 1.0f));
    }

    protected Vector3f transformVector(float x, float y, float z) {
        return transformVector(getVehicleNormalTransform(), x, y, z);
    }

    protected Vector3f transformVectorQuantized(float x, float y, float z) {
        return transformVector(getVehicleNormalTransformQuantized(), x, y, z);
    }

    protected Vector3f transformVector(Matrix3f transform, float x, float y, float z) {
        return transform.transform(new Vector3f(x, y, z));
    }

    public Matrix4f getVehicleTransform() {
        Matrix4f transform = new Matrix4f();
        transform.translate((float) posX, (float) posY, (float) posZ);
        transform.rotate(Axis.YP.rotationDegrees(-rotationYaw));
        transform.rotate(Axis.XP.rotationDegrees(rotationPitch));
        transform.rotate(Axis.ZP.rotationDegrees(getRoll()));
        return transform;
    }

    private float quantize(float value) {
        int floor = MathHelper.floor(value * 256.0f / 360.0f);
        return (floor * 360) / 256.0f;
    }

    public Matrix3f getVehicleNormalTransformQuantized() {
        Matrix3f transform = new Matrix3f();
        transform.rotate(Axis.YP.rotationDegrees(-quantize(rotationYaw)));
        transform.rotate(Axis.XP.rotationDegrees(quantize(rotationPitch)));
        transform.rotate(Axis.ZP.rotationDegrees(quantize(getRoll())));
        return transform;
    }

    public Matrix3f getVehicleNormalTransform() {
        Matrix3f transform = new Matrix3f();
        transform.rotate(Axis.YP.rotationDegrees(-rotationYaw));
        transform.rotate(Axis.XP.rotationDegrees(rotationPitch));
        transform.rotate(Axis.ZP.rotationDegrees(getRoll()));
        return transform;
    }

    public Vector3f getForwardDirection() {
        return transformVector(0.0f, 0.0f, 1.0f);
    }

    public Vector3f getRightDirection() {
        return transformVector(1.0f, 0.0f, 0.0f);
    }

    public Vector3f getTopDirection() {
        return transformVector(0.0f, 1.0f, 0.0f);
    }

    /** 1.12.2 has no Entity.getViewScale(); vehicles use the neutral scale 1.0. */
    public float getViewScale() {
        return 1.0f;
    }

    /** 1.12.2 Entity has no shouldRenderAtSqrDistance; kept for renderer parity. */
    public boolean shouldRenderAtSqrDistance(double distance) {
        double d = Config.getInstance().renderDistance * getViewScale();
        return distance < d * d;
    }

    public void chill() {
    }

    public Vec3d toVec3d(Vector3f v) {
        return new Vec3d(v.x, v.y, v.z);
    }

    public boolean isValidDimension() {
        String dimension = world.provider.getDimensionType().getName();
        Boolean allowed = Config.getInstance().validDimensions.get("minecraft:" + dimension);
        return allowed == null || allowed;
    }

    protected AxisAlignedBB getOffsetBoundingBox(BoundingBoxDescriptor descriptor) {
        Vector3f center = transformVectorQuantized(descriptor.x(), descriptor.y(), descriptor.z());
        return new AxisAlignedBB(
                center.x - descriptor.width() / 2.0 + posX,
                center.y - descriptor.height() / 2.0 + posY,
                center.z - descriptor.width() / 2.0 + posZ,
                center.x + descriptor.width() / 2.0 + posX,
                center.y + descriptor.height() / 2.0 + posY,
                center.z + descriptor.width() / 2.0 + posZ);
    }

    public List<AxisAlignedBB> getAdditionalShapes() {
        List<AxisAlignedBB> shapes = new ArrayList<>(getVehicleData().getBoundingBoxes().size());
        for (BoundingBoxDescriptor descriptor : getVehicleData().getBoundingBoxes()) {
            shapes.add(getOffsetBoundingBox(descriptor));
        }
        return shapes;
    }

    public List<AxisAlignedBB> getShapes() {
        List<AxisAlignedBB> shapes = new ArrayList<>(getAdditionalShapes());
        shapes.add(getEntityBoundingBox());
        return shapes;
    }

    /**
     * 1.12.2 port of upstream getBoundingBoxForCulling(): union the entity box with
     * every wing/tail shape so wide vehicles are never frustum-culled too early.
     */
    public AxisAlignedBB getBoundingBoxForCulling() {
        AxisAlignedBB box = getEntityBoundingBox();
        for (AxisAlignedBB shape : getAdditionalShapes()) {
            box = new AxisAlignedBB(
                    Math.min(box.minX, shape.minX),
                    Math.min(box.minY, shape.minY),
                    Math.min(box.minZ, shape.minZ),
                    Math.max(box.maxX, shape.maxX),
                    Math.max(box.maxY, shape.maxY),
                    Math.max(box.maxZ, shape.maxZ));
        }
        return box;
    }

    public Vec3d getSpeedVector() {
        return new Vec3d((lastX - secondLastX) / 10.0f, (lastY - secondLastY) / 10.0f, (lastZ - secondLastZ) / 10.0f);
    }

    public boolean isPilotCreative() {
        return getControllingPassenger() instanceof EntityPlayer && ((EntityPlayer) getControllingPassenger()).capabilities.isCreativeMode;
    }

    public double getZoom() {
        return 0.0;
    }

    public void setAnimationVariables(float tickDelta) {
        BBAnimationVariables.set("pressing_interpolated_x", pressingInterpolatedX.getSmooth(tickDelta));
        BBAnimationVariables.set("pressing_interpolated_y", pressingInterpolatedY.getSmooth(tickDelta));
        BBAnimationVariables.set("pressing_interpolated_z", pressingInterpolatedZ.getSmooth(tickDelta));
        BBAnimationVariables.set("yaw", rotationYaw);
        BBAnimationVariables.set("pitch", rotationPitch);
        BBAnimationVariables.set("roll", roll);

        Vec3d speed = getSpeedVector();
        BBAnimationVariables.set("velocity_x", (float) speed.x);
        BBAnimationVariables.set("velocity_y", (float) speed.y);
        BBAnimationVariables.set("velocity_z", (float) speed.z);
    }
}
