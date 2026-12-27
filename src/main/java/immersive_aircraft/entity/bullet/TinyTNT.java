package immersive_aircraft.entity.bullet;

import immersive_aircraft.config.Config;
import net.minecraft.entity.MoverType;
import net.minecraft.entity.item.EntityTNTPrimed;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.world.Explosion;
import net.minecraft.world.World;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.world.ExplosionEvent;

/**
 * 1.12.2 port of upstream entity/bullet/TinyTNT.java.
 * Sized 0.375x0.375; explodes on impact/fuse expiry with radius 4.0,
 * honoring Config.weaponsAreDestructive (no block damage when false).
 */
public class TinyTNT extends EntityTNTPrimed {
    public TinyTNT(World world) {
        super(world);
        setSize(0.375f, 0.375f);
    }

    public TinyTNT(World world, double x, double y, double z, net.minecraft.entity.EntityLivingBase igniter) {
        super(world, x, y, z, igniter);
        setSize(0.375f, 0.375f);
    }

    @Override
    public void onUpdate() {
        if (!this.hasNoGravity()) {
            this.motionY -= 0.04;
        }
        this.move(MoverType.SELF, this.motionX, this.motionY, this.motionZ);
        this.motionX *= 0.98;
        this.motionY *= 0.98;
        this.motionZ *= 0.98;
        if (this.onGround) {
            this.motionX *= 0.7;
            this.motionY *= -0.5;
            this.motionZ *= 0.7;
        }
        int fuse = this.getFuse() - (this.onGround ? 5 : 1);
        this.setFuse(fuse);
        if (fuse <= 0) {
            this.setDead();
            if (!this.world.isRemote) {
                this.boom();
            }
        } else {
            if (this.isInWater()) {
                this.motionX *= 0.5;
                this.motionY *= 0.5;
                this.motionZ *= 0.5;
            }
            if (this.world.isRemote) {
                this.world.spawnParticle(EnumParticleTypes.SMOKE_NORMAL, this.posX, this.posY + 0.5, this.posZ, 0.0, 0.0, 0.0);
            }
        }
    }

    private void boom() {
        Explosion explosion = new Explosion(this.world, this, this.posX, this.posY + 0.0625, this.posZ, 4.0f, false, true);
        if (MinecraftForge.EVENT_BUS.post(new ExplosionEvent.Start(this.world, explosion))) {
            return;
        }
        explosion.doExplosionA();
        // ExplosionInteraction.NONE equivalent: entity damage remains, blocks are untouched.
        if (!Config.getInstance().weaponsAreDestructive) {
            explosion.getAffectedBlockPositions().clear();
        }
        explosion.doExplosionB(true);
    }
}
