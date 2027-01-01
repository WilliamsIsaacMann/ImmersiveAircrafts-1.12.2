package immersive_aircraft.client.particle;

import net.minecraft.client.particle.Particle;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

import java.util.Random;

/**
 * Single puff of the Create Big Cannons shell explosion smoke cloud, using the 11 verbatim
 * {@code explosion_smoke_0..10.png} frames stitched into the 1.12.2 block texture atlas.
 *
 * <p>1.12.2 {@code Particle.setSize} only sets the collision AABB; visual billboard size is
 * driven by {@link #particleScale}, which is assigned explicitly here (2..6 blocks) with
 * {@code canCollide = false}. {@link CBCExplosionParticleManager} draws these puffs sorted
 * back-to-front with {@code depthMask(false)} so translucent smoke never occludes smoke
 * behind it.</p>
 */
@SideOnly(Side.CLIENT)
public class CBCExplosionSmokeParticle extends Particle {
    private static final float FIREBALL_FRICTION = 0.90f;
    private static final float SMOKE_FRICTION = 0.955f;
    private static final float HOLD_FRACTION = 0.28f;
    private static final float FADE_POWER = 1.5f;
    private static final int LAST_FRAME = CBCExplosionClient.FRAME_COUNT - 1;

    private final float baseAlpha;
    private final float expansionPerTick;
    private final float buoyancy;
    private final float turbulence;
    private final int startFrame;
    private final int frameSpan;
    private final boolean fireball;

    public CBCExplosionSmokeParticle(World world, double x, double y, double z,
                                     double vx, double vy, double vz, float scale,
                                     float shade, float alpha, int startFrame,
                                     boolean fireball, Random random) {
        super(world, x, y, z, vx, vy, vz);
        this.fireball = fireball;
        // Visual size: explicitly set particleScale (setSize only touches collision bounds).
        float s = MathHelper.clamp(scale * (0.65f + 1.10f * random.nextFloat()), 2.0f, 6.0f);
        particleScale = s * (0.75f + 0.55f * random.nextFloat());
        canCollide = false;
        setPosition(x, y, z);
        // Wide lifetime variation: 40..120 ticks.
        particleMaxAge = 40 + random.nextInt(81);
        particleGravity = 0.0f;
        baseAlpha = MathHelper.clamp(alpha * (0.70f + 0.40f * random.nextFloat()), 0.30f, 0.98f);
        if (fireball) {
            setRBGColorF(1.0f, 0.62f + 0.32f * random.nextFloat(), 0.24f + 0.40f * random.nextFloat());
        } else {
            float c = MathHelper.clamp(shade * (0.75f + 0.35f * random.nextFloat()), 0.28f, 1.0f);
            setRBGColorF(c, c, c);
        }
        setAlphaF(baseAlpha);
        expansionPerTick = fireball ? (1.008f + 0.016f * random.nextFloat())
                : (1.010f + 0.022f * random.nextFloat());
        buoyancy = fireball ? (0.0004f + 0.0012f * random.nextFloat())
                : (0.0014f + 0.0034f * random.nextFloat());
        turbulence = 0.0010f + 0.0040f * random.nextFloat();
        this.startFrame = MathHelper.clamp(startFrame, 0, LAST_FRAME);
        frameSpan = 1 + random.nextInt(LAST_FRAME - this.startFrame + 1);
        setParticleTexture(CBCExplosionClient.atlasSprite(this.startFrame));
    }

    @Override
    public int getFXLayer() {
        return 1;
    }

    @Override
    public void onUpdate() {
        prevPosX = posX;
        prevPosY = posY;
        prevPosZ = posZ;

        if (particleAge++ >= particleMaxAge) {
            setExpired();
            return;
        }

        float friction = fireball ? FIREBALL_FRICTION : SMOKE_FRICTION;
        motionX *= friction;
        motionZ *= friction;
        motionY = motionY * (fireball ? 0.93d : 0.96d) + buoyancy;
        motionX += (rand.nextDouble() - 0.5d) * turbulence;
        motionZ += (rand.nextDouble() - 0.5d) * turbulence;
        motionY += (rand.nextDouble() - 0.5d) * turbulence * 0.5d;

        move(motionX, motionY, motionZ);
        if (onGround) {
            motionX *= 0.7d;
            motionZ *= 0.7d;
        }

        float progress = MathHelper.clamp((float) particleAge / particleMaxAge, 0.0f, 1.0f);
        float eased = 1.0f - (1.0f - progress) * (1.0f - progress);
        int frame = Math.min(LAST_FRAME, startFrame + (int) (eased * frameSpan));
        setParticleTexture(CBCExplosionClient.atlasSprite(frame));

        if (progress <= HOLD_FRACTION) {
            setAlphaF(baseAlpha);
        } else {
            float tail = (1.0f - progress) / (1.0f - HOLD_FRACTION);
            setAlphaF(baseAlpha * (float) Math.pow(tail, FADE_POWER));
        }
        multipleParticleScaleBy(expansionPerTick);
    }

    /** Full-bright lightmap so the blast and smoke stay readable at night. */
    @Override
    public int getBrightnessForRender(float partialTicks) {
        return 240 | (240 << 16);
    }

    /** Exposes the particle position for sorting/diagnostics without touching protected fields. */
    public Vec3d smokePosition() {
        return new Vec3d(posX, posY, posZ);
    }
}
