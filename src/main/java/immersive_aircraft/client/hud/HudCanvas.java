package immersive_aircraft.client.hud;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.Vec3d;
import org.lwjgl.opengl.GL11;

/**
 * 1.12.2 Gui/FontRenderer/Tessellator replacement for modern GuiGraphics.
 * Coordinates and ARGB colors match upstream GuiGraphics semantics 1:1.
 */
public class HudCanvas {
    public final Minecraft client;
    public final int screenWidth;
    public final int screenHeight;

    public HudCanvas(Minecraft client, int screenWidth, int screenHeight) {
        this.client = client;
        this.screenWidth = screenWidth;
        this.screenHeight = screenHeight;
    }

    public void fill(int x1, int y1, int x2, int y2, int color) {
        net.minecraft.client.gui.Gui.drawRect(x1, y1, x2, y2, color);
    }

    public int lineHeight() {
        return client.fontRenderer.FONT_HEIGHT;
    }

    public int stringWidth(String text) {
        return text == null ? 0 : client.fontRenderer.getStringWidth(sanitize(text));
    }

    public void drawString(String text, int x, int y, int color, boolean dropShadow) {
        if (text == null) {
            return;
        }
        client.fontRenderer.drawString(sanitize(text), x, y, color | 0xFF000000, dropShadow);
    }

    public void blit(ResourceLocation texture, int x, int y, int u, int v, int w, int h, int texW, int texH) {
        blit(texture, x, y, u, v, w, h, texW, texH, 1.0f);
    }

    /**
     * Draws the 1:1 region (u, v, w, h) of the texture at (x, y) with size (w, h).
     * Matches the modern GuiGraphics.blit(ResourceLocation, int, int, int, int, int, int) overload.
     */
    public void blit(ResourceLocation texture, int x, int y, int u, int v, int w, int h,
                     int texW, int texH, float alpha) {
        drawTexturedQuad(texture, x, y, w, h,
                u / (float) texW, v / (float) texH,
                (u + w) / (float) texW, (v + h) / (float) texH, alpha);
    }

    /**
     * Draws the 16x16-style source region (u, v, uWidth, vHeight) stretched over (x, y, w, h).
     * Matches the modern 11-argument GuiGraphics.blit overload (used for the beveled panels
     * whose edges and centre are stretched tiles).
     */
    public void blitStretched(ResourceLocation texture, int x, int y, int w, int h,
                              int u, int v, int uWidth, int vHeight, int texW, int texH) {
        if (uWidth <= 0 || vHeight <= 0 || w <= 0 || h <= 0) {
            return;
        }
        drawTexturedQuad(texture, x, y, w, h,
                u / (float) texW, v / (float) texH,
                (u + uWidth) / (float) texW, (v + vHeight) / (float) texH, 1.0f);
    }

    /**
     * Shared textured-quad draw. Enables alpha blending for the quad and then RESTORES the
     * incoming GL state: 1.12.2's GuiContainer.drawScreen() draws the slot items right after
     * drawGuiContainerBackgroundLayer() and vanilla HUD code assumes blend is still enabled
     * afterwards. The previous implementation called disableBlend() and never enabled it at
     * the start, so every blit after the first was drawn unblended (semi-transparent slot
     * overlays became opaque boxes) and slot items/HUD drew with blending off.
     */
    private void drawTexturedQuad(ResourceLocation texture, float x, float y, float w, float h,
                                  float u0, float v0, float u1, float v1, float alpha) {
        boolean blendWasEnabled = GL11.glIsEnabled(GL11.GL_BLEND);
        boolean lightingWasEnabled = GL11.glIsEnabled(GL11.GL_LIGHTING);
        GlStateManager.setActiveTexture(net.minecraft.client.renderer.OpenGlHelper.defaultTexUnit);
        client.getTextureManager().bindTexture(texture);
        GlStateManager.enableTexture2D();
        GlStateManager.disableLighting();
        GlStateManager.enableAlpha();
        GlStateManager.alphaFunc(516, 0.1f); // GL_GREATER 0.1 (vanilla GuiGraphics blit)
        GlStateManager.enableBlend();
        GlStateManager.tryBlendFuncSeparate(GlStateManager.SourceFactor.SRC_ALPHA,
                GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA,
                GlStateManager.SourceFactor.ONE, GlStateManager.DestFactor.ZERO);
        GlStateManager.color(1.0f, 1.0f, 1.0f, alpha);
        Tessellator tessellator = Tessellator.getInstance();
        BufferBuilder buffer = tessellator.getBuffer();
        buffer.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_TEX);
        buffer.pos(x, y + h, 0.0).tex(u0, v1).endVertex();
        buffer.pos(x + w, y + h, 0.0).tex(u1, v1).endVertex();
        buffer.pos(x + w, y, 0.0).tex(u1, v0).endVertex();
        buffer.pos(x, y, 0.0).tex(u0, v0).endVertex();
        tessellator.draw();
        GlStateManager.color(1.0f, 1.0f, 1.0f, 1.0f);
        // Restore the incoming GL state so slot items, labels and later HUD code behave
        // exactly as they did before this blit.
        if (!blendWasEnabled) {
            GlStateManager.disableBlend();
        }
        if (lightingWasEnabled) {
            GlStateManager.enableLighting();
        }
    }

    /** Modern Vec3.zRot(angle) equivalent (rotation about +Z by angle radians). */
    public static Vec3d zRot(Vec3d v, float angle) {
        float c = (float) Math.cos(angle);
        float s = (float) Math.sin(angle);
        return new Vec3d(v.x * c - v.y * s, v.x * s + v.y * c, v.z);
    }

    public static Vec3d reverse(Vec3d v) {
        return v.scale(-1.0);
    }

    /**
     * 1.12.2's default font atlas covers Latin-1 only; map the modern HUD's
     * superscript/arrow glyphs to ASCII so no missing-glyph boxes appear.
     */
    private static String sanitize(String s) {
        StringBuilder out = new StringBuilder(s.length());
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            switch (c) {
                case '⁰': out.append('0'); break;
                case '¹': out.append('1'); break;
                case '²': out.append('2'); break;
                case '³': out.append('3'); break;
                case '⁴': out.append('4'); break;
                case '⁵': out.append('5'); break;
                case '⁶': out.append('6'); break;
                case '⁷': out.append('7'); break;
                case '⁸': out.append('8'); break;
                case '⁹': out.append('9'); break;
                case '⁺': out.append('+'); break;
                case '⁻': out.append('-'); break;
                case '⁼': out.append('='); break;
                case '⁽': out.append('('); break;
                case '⁾': out.append(')'); break;
                case '₀': out.append('0'); break;
                case '₁': out.append('1'); break;
                case '₂': out.append('2'); break;
                case '₃': out.append('3'); break;
                case '₄': out.append('4'); break;
                case '₅': out.append('5'); break;
                case '₆': out.append('6'); break;
                case '₇': out.append('7'); break;
                case '₈': out.append('8'); break;
                case '₉': out.append('9'); break;
                case '₊': out.append('+'); break;
                case '₋': out.append('-'); break;
                case '₌': out.append('='); break;
                case '₍': out.append('('); break;
                case '₎': out.append(')'); break;
                case '▲': case '⏶': case '△': out.append('^'); break;
                case '▼': case '⏷': case '▽': out.append('v'); break;
                case '⏴': out.append('<'); break;
                case '▷': out.append('>'); break;
                case '◁': out.append('<'); break;
                case '⭘': out.append('o'); break;
                case '⏺': out.append('O'); break;
                case 'ᛧ': out.append('|'); break;
                case '─': case '‑': out.append('-'); break;
                case '·': out.append('.'); break;
                case '¯': out.append('~'); break;
                default: out.append(c); break;
            }
        }
        return out.toString();
    }
}
