package immersive_aircraft.client.particle;

import immersive_aircraft.Main;
import net.minecraft.client.Minecraft;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleManager;
import net.minecraft.client.renderer.ActiveRenderInfo;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.texture.TextureMap;
import net.minecraft.client.renderer.texture.TextureManager;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.entity.Entity;
import net.minecraft.world.World;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import org.lwjgl.opengl.GL11;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Particle manager that renders the CBC shell explosion smoke with correct alpha compositing
 * (the 1.12.2 smoke fix proven on the engine smoke plume).
 *
 * <p>Vanilla 1.12.2 {@code ParticleManager.renderParticles} calls
 * {@code GlStateManager.depthMask(true)} for FX layer 1 (block-atlas particles), so every
 * translucent puff writes depth and hides puffs drawn behind it. This manager diverts
 * {@link CBCExplosionSmokeParticle} into its own list and draws them after vanilla particles,
 * sorted back-to-front with {@code depthMask(false)} (depth test still on, so terrain
 * occludes smoke correctly).</p>
 */
@SideOnly(Side.CLIENT)
public final class CBCExplosionParticleManager extends ParticleManager {
    private final List<CBCExplosionSmokeParticle> smoke = new ArrayList<>();
    private final Comparator<CBCExplosionSmokeParticle> backToFront = (a, b) ->
            Double.compare(distSq(b), distSq(a));

    public CBCExplosionParticleManager(World world, TextureManager renderer) {
        super(world, renderer);
    }

    private static double distSq(CBCExplosionSmokeParticle p) {
        net.minecraft.util.math.Vec3d pos = p.smokePosition();
        double dx = pos.x - Particle.interpPosX;
        double dy = pos.y - Particle.interpPosY;
        double dz = pos.z - Particle.interpPosZ;
        return dx * dx + dy * dy + dz * dz;
    }

    @Override
    public void addEffect(Particle particle) {
        if (particle instanceof CBCExplosionSmokeParticle) {
            smoke.add((CBCExplosionSmokeParticle) particle);
        } else {
            super.addEffect(particle);
        }
    }

    @Override
    public void updateEffects() {
        super.updateEffects();
        for (int i = smoke.size() - 1; i >= 0; i--) {
            CBCExplosionSmokeParticle p = smoke.get(i);
            try {
                p.onUpdate();
            } catch (Throwable t) {
                Main.LOGGER.error("[immersive_aircraft] ticking CBC explosion smoke particle", t);
                smoke.remove(i);
                continue;
            }
            if (!p.isAlive()) {
                smoke.remove(i);
            }
        }
    }

    @Override
    public void clearEffects(World world) {
        super.clearEffects(world);
        smoke.clear();
    }

    @Override
    public void renderParticles(Entity entityIn, float partialTicks) {
        super.renderParticles(entityIn, partialTicks);
        if (smoke.isEmpty()) {
            return;
        }
        // super.renderParticles sets Particle.interpPosX/Y/Z and cameraViewDir.
        smoke.sort(backToFront);

        float rotationX = ActiveRenderInfo.getRotationX();
        float rotationZ = ActiveRenderInfo.getRotationZ();
        float rotationYZ = ActiveRenderInfo.getRotationYZ();
        float rotationXY = ActiveRenderInfo.getRotationXY();
        float rotationXZ = ActiveRenderInfo.getRotationXZ();

        boolean prevBlend = GL11.glIsEnabled(GL11.GL_BLEND);
        boolean prevAlpha = GL11.glIsEnabled(GL11.GL_ALPHA_TEST);
        boolean prevDepthTest = GL11.glIsEnabled(GL11.GL_DEPTH_TEST);
        boolean prevCull = GL11.glIsEnabled(GL11.GL_CULL_FACE);

        GlStateManager.enableBlend();
        GlStateManager.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA);
        GlStateManager.alphaFunc(516, 0.003921569F);
        GlStateManager.enableDepth();
        // The core smoke fix: never write depth for translucent smoke.
        GlStateManager.depthMask(false);
        GlStateManager.disableCull();
        GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
        Minecraft.getMinecraft().getTextureManager().bindTexture(TextureMap.LOCATION_BLOCKS_TEXTURE);

        Tessellator tessellator = Tessellator.getInstance();
        BufferBuilder buffer = tessellator.getBuffer();
        buffer.begin(GL11.GL_QUADS, DefaultVertexFormats.PARTICLE_POSITION_TEX_COLOR_LMAP);
        for (CBCExplosionSmokeParticle p : smoke) {
            try {
                p.renderParticle(buffer, entityIn, partialTicks,
                        rotationX, rotationZ, rotationYZ, rotationXY, rotationXZ);
            } catch (Throwable t) {
                Main.LOGGER.error("[immersive_aircraft] rendering CBC explosion smoke particle", t);
            }
        }
        tessellator.draw();

        // Mirror vanilla ParticleManager.renderParticles post-state exactly.
        GlStateManager.depthMask(true);
        GlStateManager.disableBlend();
        GlStateManager.alphaFunc(516, 0.1F);
        if (!prevBlend) GlStateManager.disableBlend();
        if (!prevAlpha) GlStateManager.disableAlpha();
        if (!prevDepthTest) GlStateManager.disableDepth();
        if (prevCull) GlStateManager.enableCull();
    }

    @Override
    public String getStatistics() {
        return super.getStatistics() + " (" + smoke.size() + " CBC explosion smoke)";
    }
}
