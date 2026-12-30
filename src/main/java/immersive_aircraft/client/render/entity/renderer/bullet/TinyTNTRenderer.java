package immersive_aircraft.client.render.entity.renderer.bullet;

import immersive_aircraft.entity.bullet.TinyTNT;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BlockRendererDispatcher;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.entity.Render;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.client.renderer.texture.TextureMap;
import net.minecraft.init.Blocks;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.MathHelper;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

/**
 * 1.12.2 port of upstream client/render/entity/renderer/bullet/TinyTNTRenderer.java.
 *
 * <p>Modern code: pushPose, translate(0, 0.5, 0), fuse flash scale (f = clamp(1 - (fuse -
 * partial + 1) / 10, 0, 1); f *= f; f *= f; scale(1 + f * 0.3)), scale(0.375), rotate Y -90,
 * translate(-0.5, -0.5, 0.5), rotate Y 90, renderWhiteSolidBlock(Blocks.TNT, ..., fuse / 5 % 2
 * == 0), popPose. shadowRadius 0.2.</p>
 *
 * <p>1.12.2 has no TntMinecartRenderer.renderWhiteSolidBlock; the white flash pass below is
 * the exact 1.12.2 RenderTNTPrimed implementation (disableTexture2D, disableLighting,
 * enableBlend, blendFunc SRC_ALPHA/DST_ALPHA, color(1,1,1,flash), polygon offset -3,
 * re-render the TNT block model, restore).</p>
 *
 * <p>TinyTNT extends EntityTNTPrimed in the port, so without this renderer the vanilla
 * RenderTNTPrimed would draw a full-size TNT block for it (RenderManager walks superclasses
 * when looking up an entity renderer).</p>
 */
@SideOnly(Side.CLIENT)
public class TinyTNTRenderer extends Render<TinyTNT> {
    public TinyTNTRenderer(RenderManager renderManager) {
        super(renderManager);
        this.shadowSize = 0.2f;
    }

    @Override
    public void doRender(TinyTNT entity, double x, double y, double z, float entityYaw, float partialTicks) {
        BlockRendererDispatcher blockRenderer = Minecraft.getMinecraft().getBlockRendererDispatcher();
        GlStateManager.pushMatrix();
        try {
            GlStateManager.translate((float) x, (float) y + 0.5f, (float) z);

            int fuse = entity.getFuse();
            if ((float) fuse - partialTicks + 1.0f < 10.0f) {
                float f = 1.0f - ((float) fuse - partialTicks + 1.0f) / 10.0f;
                f = MathHelper.clamp(f, 0.0f, 1.0f);
                f *= f;
                f *= f;
                float g = 1.0f + f * 0.3f;
                GlStateManager.scale(g, g, g);
            }

            GlStateManager.scale(0.375f, 0.375f, 0.375f);
            GlStateManager.rotate(-90.0f, 0.0f, 1.0f, 0.0f);
            GlStateManager.translate(-0.5f, -0.5f, 0.5f);
            GlStateManager.rotate(90.0f, 0.0f, 1.0f, 0.0f);

            this.bindTexture(TextureMap.LOCATION_BLOCKS_TEXTURE);
            blockRenderer.renderBlockBrightness(Blocks.TNT.getDefaultState(), 1.0f);

            // 1.12.2 RenderTNTPrimed white flash overlay (modern renderWhiteSolidBlock).
            float flash = (1.0f - ((float) fuse - partialTicks + 1.0f) / 100.0f) * 0.8f;
            if (fuse / 5 % 2 == 0) {
                GlStateManager.disableTexture2D();
                GlStateManager.disableLighting();
                GlStateManager.enableBlend();
                GlStateManager.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA,
                        GlStateManager.DestFactor.DST_ALPHA);
                GlStateManager.color(1.0f, 1.0f, 1.0f, flash);
                GlStateManager.doPolygonOffset(-3.0f, -3.0f);
                GlStateManager.enablePolygonOffset();
                blockRenderer.renderBlockBrightness(Blocks.TNT.getDefaultState(), 1.0f);
                GlStateManager.doPolygonOffset(0.0f, 0.0f);
                GlStateManager.disablePolygonOffset();
                GlStateManager.color(1.0f, 1.0f, 1.0f, 1.0f);
                GlStateManager.disableBlend();
                GlStateManager.enableLighting();
                GlStateManager.enableTexture2D();
            }
        } finally {
            GlStateManager.popMatrix();
        }
        super.doRender(entity, x, y, z, entityYaw, partialTicks);
    }

    @Override
    protected ResourceLocation getEntityTexture(TinyTNT entity) {
        return TextureMap.LOCATION_BLOCKS_TEXTURE;
    }
}
