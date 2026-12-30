package immersive_aircraft.client.render.entity.renderer.bullet;

import immersive_aircraft.Main;
import immersive_aircraft.entity.bullet.BulletEntity;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.entity.Render;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import org.lwjgl.opengl.GL11;

/**
 * 1.12.2 port of upstream client/render/entity/renderer/bullet/BulletEntityRenderer.java.
 *
 * <p>Modern code: pushPose, scale(getScale), translate(0, 0.5, 0), mulPose(cameraOrientation()),
 * mulPose(YP.rotationDegrees(180)), then a 1x1 quad from (-0.5,-0.5) to (0.5,0.5) with
 * entityCutoutNoCull texture and UVs (0,0)..(1,1) (v flipped: top of texture at the top of
 * the quad). Camera orientation in modern MC is Ry(180deg - yaw) * Rx(-pitch), which in
 * 1.12.2's Euler helpers is rotate(180 - playerViewY, Y), rotate(-playerViewX, X) followed
 * by the extra rotate(180, Y). RenderSnowball uses the same billboard transform.</p>
 */
@SideOnly(Side.CLIENT)
public class BulletEntityRenderer<T extends BulletEntity> extends Render<T> {
    private static final ResourceLocation TEXTURE = Main.locate("textures/entity/bullet.png");

    public BulletEntityRenderer(RenderManager renderManager) {
        super(renderManager);
    }

    @Override
    public void doRender(T entity, double x, double y, double z, float entityYaw, float partialTicks) {
        GlStateManager.pushMatrix();
        try {
            float scale = entity.getScale();
            GlStateManager.translate((float) x, (float) y, (float) z);
            GlStateManager.scale(scale, scale, scale);
            GlStateManager.translate(0.0f, 0.5f, 0.0f);

            // Upstream: mulPose(cameraOrientation()) then mulPose(Axis.YP.rotationDegrees(180)).
            // cameraOrientation() == Ry(PI - viewYaw) * Rx(-viewPitch); playback with the 1.12.2
            // render manager view angles (playerViewY includes the front-view +180 flip).
            GlStateManager.rotate(180.0f - this.renderManager.playerViewY, 0.0f, 1.0f, 0.0f);
            GlStateManager.rotate(-this.renderManager.playerViewX, 1.0f, 0.0f, 0.0f);
            GlStateManager.rotate(180.0f, 0.0f, 1.0f, 0.0f);

            this.bindEntityTexture(entity);

            boolean lightingWasEnabled = GL11.glIsEnabled(GL11.GL_LIGHTING);
            boolean cullWasEnabled = GL11.glIsEnabled(GL11.GL_CULL_FACE);
            boolean blendWasEnabled = GL11.glIsEnabled(GL11.GL_BLEND);

            GlStateManager.color(1.0f, 1.0f, 1.0f, 1.0f);
            GlStateManager.disableLighting();
            GlStateManager.disableCull();
            GlStateManager.enableTexture2D();
            GlStateManager.enableAlpha();
            GlStateManager.alphaFunc(GL11.GL_GREATER, 0.1f);
            // RenderType.entityCutoutNoCull: cutout alpha test, no blending needed for the
            // opaque pixels but keep blending on so a partially translucent sprite matches
            // modern rendering.
            GlStateManager.enableBlend();
            GlStateManager.tryBlendFuncSeparate(GlStateManager.SourceFactor.SRC_ALPHA,
                    GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA,
                    GlStateManager.SourceFactor.ONE, GlStateManager.DestFactor.ZERO);

            Tessellator tessellator = Tessellator.getInstance();
            BufferBuilder buffer = tessellator.getBuffer();
            buffer.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_TEX);
            // Upstream vertex() order:
            //   (x=0,y=0,u=0,v=1) (-0.5,-0.5)
            //   (x=1,y=0,u=1,v=1) ( 0.5,-0.5)
            //   (x=1,y=1,u=1,v=0) ( 0.5, 0.5)
            //   (x=0,y=1,u=0,v=0) (-0.5, 0.5)
            buffer.pos(-0.5, -0.5, 0.0).tex(0.0, 1.0).endVertex();
            buffer.pos(0.5, -0.5, 0.0).tex(1.0, 1.0).endVertex();
            buffer.pos(0.5, 0.5, 0.0).tex(1.0, 0.0).endVertex();
            buffer.pos(-0.5, 0.5, 0.0).tex(0.0, 0.0).endVertex();
            tessellator.draw();

            // Restore the GL state the entity renderer expects.
            if (!blendWasEnabled) {
                GlStateManager.disableBlend();
            }
            if (cullWasEnabled) {
                GlStateManager.enableCull();
            }
            if (lightingWasEnabled) {
                GlStateManager.enableLighting();
            }
            GlStateManager.color(1.0f, 1.0f, 1.0f, 1.0f);
        } finally {
            GlStateManager.popMatrix();
        }
        super.doRender(entity, x, y, z, entityYaw, partialTicks);
    }

    @Override
    protected ResourceLocation getEntityTexture(T entity) {
        return TEXTURE;
    }
}
