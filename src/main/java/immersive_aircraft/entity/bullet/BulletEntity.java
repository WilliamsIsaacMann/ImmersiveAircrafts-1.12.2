package immersive_aircraft.entity.bullet;

import immersive_aircraft.combat.CombatUtils;
import net.minecraft.entity.Entity;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.DamageSource;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

import java.util.List;

/**
 * 1.12.2 port of upstream entity/bullet/BulletEntity.java (AbstractHurtingProjectile -> Entity).
 * Sized 0.25x0.25, fire immune, projectile motion with single-target damage on impact.
 */
public class BulletEntity extends Entity {
    private static final float SCALE = 0.25f;
    private float damage = 1.0f;
    private Entity owner;

    public BulletEntity(World world) {
        super(world);
        setSize(SCALE, SCALE);
        this.isImmuneToFire = true;
    }

    public float getScale() {
        return SCALE;
    }

    /** Convenience overload matching upstream's Vector3f-based setPos(float,float,float). */
    public void setPos(float x, float y, float z) {
        this.setPosition((double) x, (double) y, (double) z);
    }

    public float getDamage() {
        return damage;
    }

    public void setDamage(float damage) {
        this.damage = damage;
    }

    public Entity getOwner() {
        return owner;
    }

    public void setOwner(Entity owner) {
        this.owner = owner;
    }

    /** Mirrors 1.14+ Entity#shoot(double,double,double,float,float). */
    public void shoot(double x, double y, double z, float speed, float inaccuracy) {
        float length = (float) Math.sqrt(x * x + y * y + z * z);
        if (length > 1.0E-6f) {
            x /= length;
            y /= length;
            z /= length;
        }
        x *= speed;
        y *= speed;
        z *= speed;
        float spread = inaccuracy * 0.0075f;
        this.motionX = x + this.rand.nextGaussian() * spread;
        this.motionY = y + this.rand.nextGaussian() * spread;
        this.motionZ = z + this.rand.nextGaussian() * spread;
        this.rotationYaw = (float) (Math.atan2(x, z) * 180.0 / Math.PI);
        this.rotationPitch = (float) (Math.atan2(y, Math.sqrt(x * x + z * z)) * 180.0 / Math.PI);
        this.prevRotationYaw = this.rotationYaw;
        this.prevRotationPitch = this.rotationPitch;
        this.velocityChanged = true;
    }

    @Override
    protected void entityInit() {
    }

    @Override
    public void onUpdate() {
        super.onUpdate();

        Vec3d start = new Vec3d(this.posX, this.posY, this.posZ);
        Vec3d end = new Vec3d(this.posX + this.motionX, this.posY + this.motionY, this.posZ + this.motionZ);
        RayTraceResult blockHit = this.world.rayTraceBlocks(start, end, false, true, false);
        double hitDistance = blockHit == null ? Double.MAX_VALUE : blockHit.hitVec.distanceTo(start);

        Entity hitEntity = null;
        AxisAlignedBB searchBox = this.getEntityBoundingBox()
                .expand(this.motionX, this.motionY, this.motionZ)
                .grow(0.5f);
        List<Entity> candidates = this.world.getEntitiesInAABBexcluding(this, searchBox,
                target -> CombatUtils.canHitEntity(this, target));
        for (Entity candidate : candidates) {
            AxisAlignedBB box = candidate.getEntityBoundingBox().grow(0.3f);
            RayTraceResult entityHit = box.calculateIntercept(start, end);
            if (entityHit != null) {
                double d = entityHit.hitVec.distanceTo(start);
                if (d < hitDistance) {
                    hitDistance = d;
                    hitEntity = candidate;
                }
            }
        }

        if (hitEntity != null) {
            onHitEntity(hitEntity);
            this.setDead();
            return;
        }
        if (blockHit != null) {
            onHit(blockHit);
            this.setDead();
            return;
        }

        this.setPosition(this.posX + this.motionX, this.posY + this.motionY, this.posZ + this.motionZ);
        if (this.ticksExisted > 200 || this.motionX * this.motionX + this.motionY * this.motionY + this.motionZ * this.motionZ < 0.01) {
            this.setDead();
        }
    }

    protected void onHitEntity(Entity target) {
        if (CombatUtils.canHitEntity(this, target)) {
            target.attackEntityFrom(CombatUtils.hurtSource(this, this.owner), damage);
        }
    }

    protected void onHit(RayTraceResult result) {
        // Impact is handled by discard in onUpdate; kept for parity with upstream.
        if (!this.world.isRemote) {
            BlockPos pos = result.getBlockPos();
            if (pos != null) {
                this.world.playEvent(2001, pos, net.minecraft.block.Block.getStateId(this.world.getBlockState(pos)));
            }
        }
    }

    @Override
    public boolean canBeCollidedWith() {
        return false;
    }

    @Override
    public boolean attackEntityFrom(DamageSource source, float amount) {
        return false;
    }

    @Override
    public boolean isInRangeToRenderDist(double distance) {
        double d = this.getEntityBoundingBox().getAverageEdgeLength() * 10.0;
        if (Double.isNaN(d)) {
            d = 10.0;
        }
        d *= 64.0;
        return distance < d * d * getScale();
    }

    @Override
    protected void writeEntityToNBT(NBTTagCompound compound) {
        compound.setFloat("damage", this.damage);
    }

    @Override
    protected void readEntityFromNBT(NBTTagCompound compound) {
        if (compound.hasKey("damage", 99)) {
            this.damage = compound.getFloat("damage");
        }
    }
}
