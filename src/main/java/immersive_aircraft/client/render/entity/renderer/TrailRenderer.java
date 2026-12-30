package immersive_aircraft.client.render.entity.renderer;

import immersive_aircraft.Main;
import immersive_aircraft.client.render.entity.renderer.utils.BBModelRenderer;
import immersive_aircraft.entity.misc.Trail;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.util.ResourceLocation;
import org.lwjgl.opengl.GL11;

/**
 * 1.12.2 port of upstream TrailRenderer.
 *
 * <p>Trail buffer entries are world-space points (7 floats: first xyz, second
 * xyz, strength). Rendering subtracts the 1.12.2 entity-render frame origin
 * ({@code RenderManager.renderPos}, the interpolated render-view entity
 * position recovered by the caller from {@code doRender}'s camera-relative
 * offsets), so the quads land where the trail was recorded; upstream's
 * {@code matrices.normal()} of the pre-rotation pose is likewise identity.</p>
 */
public class TrailRenderer {
    private static final ResourceLocation TRAIL_TEXTURE = Main.locate("textures/entity/trail.png");

    public static void render(Trail trail, double renderPosX, double renderPosY, double renderPosZ) {
        if (trail.nullEntries >= trail.size || trail.entries == 0) {
            return;
        }

        int light = BBModelRenderer.FULL_LIGHT;
        net.minecraft.client.renderer.OpenGlHelper.setLightmapTextureCoords(
                net.minecraft.client.renderer.OpenGlHelper.lightmapTexUnit, light & 0xFFFF, light >>> 16);

        GlStateManager.setActiveTexture(net.minecraft.client.renderer.OpenGlHelper.defaultTexUnit);
        Minecraft.getMinecraft().getTextureManager().bindTexture(TRAIL_TEXTURE);
        GlStateManager.enableTexture2D();
        GlStateManager.disableLighting();
        GlStateManager.disableCull();
        GlStateManager.disableAlpha();
        GlStateManager.enableBlend();
        GlStateManager.blendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE);
        GlStateManager.depthMask(false);
        GlStateManager.color(1.0f, 1.0f, 1.0f, 1.0f);

        Tessellator tessellator = Tessellator.getInstance();
        BufferBuilder buffer = tessellator.getBuffer();
        buffer.begin(GL11.GL_QUADS, BBModelRenderer.MODEL_FORMAT);

        for (int i = 1; i < Math.min(trail.entries, trail.size); i++) {
            int pre = ((i + trail.lastIndex - 1) % trail.size) * 7;
            int index = ((i + trail.lastIndex) % trail.size) * 7;

            int a1 = clampAlpha((1.0f - (float) i / trail.size) * 255.0f * trail.buffer[pre + 6]);
            int a2 = i == (trail.size - 1) ? 0 : clampAlpha((1.0f - ((float) i + 1) / trail.size) * 255.0f * trail.buffer[index + 6]);

            vertex(buffer, trail, pre, 0.0f, 0.0f, renderPosX, renderPosY, renderPosZ, a1, light);
            vertex(buffer, trail, pre + 3, 0.0f, 1.0f, renderPosX, renderPosY, renderPosZ, a1, light);
            vertex(buffer, trail, index + 3, 1.0f, 1.0f, renderPosX, renderPosY, renderPosZ, a2, light);
            vertex(buffer, trail, index, 1.0f, 0.0f, renderPosX, renderPosY, renderPosZ, a2, light);

            // Double-sided (anti-culling) reverse quad
            vertex(buffer, trail, index, 1.0f, 0.0f, renderPosX, renderPosY, renderPosZ, a2, light);
            vertex(buffer, trail, index + 3, 1.0f, 1.0f, renderPosX, renderPosY, renderPosZ, a2, light);
            vertex(buffer, trail, pre + 3, 0.0f, 1.0f, renderPosX, renderPosY, renderPosZ, a1, light);
            vertex(buffer, trail, pre, 0.0f, 0.0f, renderPosX, renderPosY, renderPosZ, a1, light);
        }

        tessellator.draw();
        GlStateManager.depthMask(true);
        GlStateManager.blendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
        GlStateManager.disableBlend();
        GlStateManager.enableAlpha();
        GlStateManager.enableCull();
        GlStateManager.enableLighting();
    }

    private static int clampAlpha(float alpha) {
        return Math.max(0, Math.min(255, (int) alpha));
    }

    private static void vertex(BufferBuilder buffer, Trail trail, int index, float u, float v,
                               double renderPosX, double renderPosY, double renderPosZ,
                               int alpha, int light) {
        float x = (float) (trail.buffer[index] - renderPosX);
        float y = (float) (trail.buffer[index + 1] - renderPosY);
        float z = (float) (trail.buffer[index + 2] - renderPosZ);
        int gray = Math.max(0, Math.min(255, (int) (trail.gray * 255.0f)));
        buffer.pos(x, y, z)
                .tex(u, v)
                .lightmap(light & 0xFFFF, light >>> 16)
                .color(gray, gray, gray, alpha)
                .normal(1.0f, 0.0f, 0.0f)
                .endVertex();
    }
}
