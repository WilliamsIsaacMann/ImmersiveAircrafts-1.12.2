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
 * <p>The animation starts at frame 4 (dark warm exhaust) and progresses to
 * frame 9 (cool gray smoke) so a damaged or running engine produces real dark
 * smoke rather than bright fire. Physics mirrors CBC's ShellExplosionSmokeParticle:
 * strong momentum drag, heat-driven buoyancy that cools over life, turbulence,
 * ground friction, constant-then-fading alpha and slow puff expansion.</p>
 *
 * <p>Rendered on FX layer 1 (the 1.12.2 block texture atlas) via a custom
 * {@code TextureAtlasSprite}, with a modest brightness boost so smoke stays
 * visible at night.</p>
 */
@SideOnly(Side.CLIENT)
public class EngineSmokeParticle extends Particle {
    private static final float FRICTION = 0.97f;
    private static final float BUOYANCY = 0.0018f;
    private static final float HEAT_DECAY = 0.985f;
    private static final float HOLD_FRACTION = 0.4f;
    private static final float FADE_POWER = 1.4f;

    private final float baseAlpha;
    private float heat;

    public EngineSmokeParticle(World world, double x, double y, double z,
                               double vx, double vy, double vz, float scale, float darkness) {
        super(world, x, y, z, vx, vy, vz);
        float s = MathHelper.clamp(scale, 0.5f, 6.0f);
        setSize(0.25f * s, 0.25f * s);
        // In 1.12.2 setSize() only sets the collision AABB; Particle.renderParticle
        // draws a quad with half-edge (0.1 * particleScale), so particleScale MUST be
        // set explicitly - otherwise every custom Particle renders as a ~0.2-block speck.
        particleScale = s * (0.8f + 0.4f * rand.nextFloat());
        canCollide = false;
        setPosition(x, y, z);
        particleMaxAge = 48 + rand.nextInt(32);
        particleGravity = 0.0f;
        heat = 0.6f + 0.4f * rand.nextFloat();
        // The CBC late frames are already dark charcoal (RGB 43..86); multiplying them
        // by a low shade made puffs nearly black and invisible. Keep close to white.
        float shade = MathHelper.clamp(darkness, 0.35f, 1.0f) * (0.88f + 0.12f * rand.nextFloat());
        setRBGColorF(shade, shade, shade);
        baseAlpha = 1.0f;
        setAlphaF(baseAlpha);
        setParticleTexture(EngineSmokeClient.atlasSprite(EngineSmokeClient.FIRST_FRAME));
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

        motionX *= FRICTION;
        motionZ *= FRICTION;
        motionY = motionY * 0.94d + BUOYANCY * heat;
        heat *= HEAT_DECAY;
        motionX += (rand.nextDouble() - 0.5d) * 0.002d;
        motionZ += (rand.nextDouble() - 0.5d) * 0.002d;
        motionY += (rand.nextDouble() - 0.5d) * 0.001d;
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
        float spriteProgress = 1.0f - inv * inv * inv * inv;
        int offset = Math.min(EngineSmokeClient.LAST_FRAME - EngineSmokeClient.FIRST_FRAME,
                (int) (spriteProgress * (EngineSmokeClient.LAST_FRAME - EngineSmokeClient.FIRST_FRAME + 1)));
        setParticleTexture(EngineSmokeClient.atlasSprite(EngineSmokeClient.FIRST_FRAME + offset));

        if (progress <= HOLD_FRACTION) {
            setAlphaF(baseAlpha);
        } else {
            float tail = (1.0f - progress) / (1.0f - HOLD_FRACTION);
            setAlphaF(baseAlpha * (float) Math.pow(tail, FADE_POWER));
        }
        multipleParticleScaleBy(1.012f);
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
