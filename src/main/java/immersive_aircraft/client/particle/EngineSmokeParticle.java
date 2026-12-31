package immersive_aircraft.client.particle;

import net.minecraft.client.Minecraft;
import net.minecraft.client.particle.Particle;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.World;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

/**
 * Engine/damage smoke puff for the 1.12.2 biplane, using the verbatim
 * CreateBigCannonsTNT {@code explosion_smoke0..9.png} texture frames.
 *
 * <p>Every puff rolls wide random variation in size, lifetime, opacity, shade,
 * drift, expansion, buoyancy and frame progression so a plume never looks like
 * a uniform stream of identical billboards. Drawn by
 * {@link EngineSmokeParticleManager} with depthMask(false) and back-to-front
 * sorting so translucent puffs blend over each other instead of occluding.</p>
 */
@SideOnly(Side.CLIENT)
public class EngineSmokeParticle extends Particle {
    private static final float FRICTION = 0.955f;
    private static final float HEAT_DECAY = 0.985f;
    private static final float HOLD_FRACTION = 0.30f;
    private static final float FADE_POWER = 1.5f;

    private final float baseAlpha;
    private final float expansionPerTick;
    private final float buoyancy;
    private float heat;
    private final float turbulence;
    private final int startFrame;
    private final int frameSpan;

    public EngineSmokeParticle(World world, double x, double y, double z,
                               double vx, double vy, double vz, float scale, float darkness) {
        super(world, x, y, z, vx, vy, vz);
        // Large size variation: 0.5x .. 2.2x the requested scale.
        float s = MathHelper.clamp(scale * (0.5f + 1.7f * rand.nextFloat()), 0.6f, 8.0f);
        setSize(0.25f * s, 0.25f * s);
        // In 1.12.2 setSize only sets the collision AABB; particleScale drives the quad.
        particleScale = s * (0.7f + 0.6f * rand.nextFloat());
        canCollide = false;
        setPosition(x, y, z);
        // Wide lifetime variation: ~1.5 .. 7 seconds.
        particleMaxAge = 30 + rand.nextInt(110);
        particleGravity = 0.0f;
        heat = 0.45f + 0.75f * rand.nextFloat();
        baseAlpha = MathHelper.clamp(darkness * (0.45f + 0.55f * rand.nextFloat()), 0.32f, 0.95f);
        float shade = MathHelper.clamp(darkness * (0.70f + 0.30f * rand.nextFloat()), 0.45f, 1.0f);
        setRBGColorF(shade, shade, shade);
        setAlphaF(baseAlpha);
        expansionPerTick = 1.004f + 0.020f * rand.nextFloat();
        buoyancy = 0.0008f + 0.0024f * rand.nextFloat();
        turbulence = 0.0008f + 0.0042f * rand.nextFloat();
        startFrame = EngineSmokeClient.FIRST_FRAME + rand.nextInt(3); // 4..6
        frameSpan = 1 + rand.nextInt(EngineSmokeClient.LAST_FRAME - startFrame + 1);
        setParticleTexture(EngineSmokeClient.atlasSprite(startFrame));
    }

    @Override
    public int getFXLayer() {
        return 1;
    }

    /** Exposes position for depth sorting from EngineSmokeParticleManager. */
    public net.minecraft.util.math.Vec3d smokePosition() {
        return new net.minecraft.util.math.Vec3d(posX, posY, posZ);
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

        motionX *= FRICTION;
        motionZ *= FRICTION;
        motionY = motionY * 0.94d + buoyancy * heat;
        heat *= HEAT_DECAY;
        motionX += (rand.nextDouble() - 0.5d) * turbulence;
        motionZ += (rand.nextDouble() - 0.5d) * turbulence;
        motionY += (rand.nextDouble() - 0.5d) * turbulence * 0.5d;
        if (heat < 0.12f) {
            motionY -= 0.0008d;
        }

        move(motionX, motionY, motionZ);
        if (onGround) {
            motionX *= 0.7d;
            motionZ *= 0.7d;
        }

        float progress = MathHelper.clamp((float) particleAge / particleMaxAge, 0.0f, 1.0f);
        float inv = 1.0f - progress;
        int offset = (int) ((1.0f - inv * inv * inv) * frameSpan);
        int frame = Math.min(EngineSmokeClient.LAST_FRAME, startFrame + offset);
        setParticleTexture(EngineSmokeClient.atlasSprite(frame));

        if (progress <= HOLD_FRACTION) {
            setAlphaF(baseAlpha);
        } else {
            float tail = (1.0f - progress) / (1.0f - HOLD_FRACTION);
            setAlphaF(baseAlpha * (float) Math.pow(tail, FADE_POWER));
        }
        multipleParticleScaleBy(expansionPerTick);
    }

    /** Keeps smoke visible at night without glowing brighter than daylight smoke. */
    @Override
    public int getBrightnessForRender(float partialTicks) {
        int light = super.getBrightnessForRender(partialTicks);
        int block = Math.min(240, (light & 0xFF) + 120);
        int sky = Math.min(240, (light >> 16 & 0xFF) + 120);
        return block | sky << 16;
    }
}
