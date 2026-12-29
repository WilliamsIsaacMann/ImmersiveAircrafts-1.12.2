package immersive_aircraft.client.render.entity.renderer.utils;

import immersive_aircraft.entity.VehicleEntity;
import immersive_aircraft.resources.bbmodel.*;
import immersive_aircraft.util.Utils;
import immersive_aircraft.util.math.Axis;
import immersive_aircraft.util.math.Matrix3f;
import immersive_aircraft.util.math.Quaternionf;
import immersive_aircraft.util.math.Vector3f;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.client.renderer.vertex.VertexFormat;
import net.minecraft.item.EnumDyeColor;
import net.minecraft.tileentity.BannerPattern;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import org.lwjgl.opengl.GL11;

import java.nio.FloatBuffer;
import java.util.List;

/**
 * 1.12.2 port of upstream BBModelRenderer.
 *
 * <p>1.12.2 fixed-function rendering replaces the modern MultiBufferSource /
 * RenderType with Tessellator + GlStateManager. A custom VertexFormat carries
 * position, texture UV, lightmap UV (short), per-vertex RGBA colour and normal,
 * which is the fixed-function equivalent of
 * {@code RenderType.entityCutout(texture)}.</p>
 *
 * <p><b>Texture V convention:</b> Blockbench/BBModel UVs are top-down (v=0 is
 * the top of the PNG). 1.12.2 Minecraft uploads PNG rows top-first via
 * TextureUtil.uploadTextureMipmap (glTexImage2D with row 0 at t=0), so GL
 * texture coordinate V=0 is ALSO the top of the texture — verified by vanilla
 * Gui.drawTexturedModalRect, whose top edge uses textureY * (1/256) and whose
 * bottom edge uses (textureY + height) * (1/256). Therefore UVs are emitted
 * verbatim as {@code (v.u, v.v)}, with no {@code 1 - v} flip.</p>
 */
public class BBModelRenderer {
    /** POSITION, TEX0, TEX1(lightmap), COLOR, NORMAL + padding. */
    public static final VertexFormat MODEL_FORMAT = new VertexFormat()
            .addElement(DefaultVertexFormats.POSITION_3F)
            .addElement(DefaultVertexFormats.TEX_2F)
            .addElement(DefaultVertexFormats.TEX_2S)
            .addElement(DefaultVertexFormats.COLOR_4UB)
            .addElement(DefaultVertexFormats.NORMAL_3B)
            .addElement(DefaultVertexFormats.PADDING_1B);

    private static final ResourceLocation BANNER_BASE = new ResourceLocation("minecraft", "textures/entity/banner_base.png");
    /** Full-bright combined light (sky 240, block 240) matching 1.12.2's lightmap packing. */
    public static final int FULL_LIGHT = (240 << 16) | 240;

    /** Combined light at the entity position, equivalent to upstream's dispatcher light. */
    public static int lightFor(VehicleEntity entity) {
        if (entity == null || entity.world == null) {
            return FULL_LIGHT;
        }
        return entity.world.getCombinedLight(new BlockPos(entity.posX, entity.posY, entity.posZ), 0);
    }

    @FunctionalInterface
    public interface TextureProvider {
        /** Returns a texture override for a face, or null to use face.texture.location. */
        ResourceLocation getTexture(BBFaceContainer container, BBFace face);
    }

    public static final TextureProvider DEFAULT_TEXTURE_PROVIDER = (container, face) ->
            face.texture != null ? face.texture.location : BANNER_BASE;

    private static final ThreadLocal<FloatBuffer> MATRIX_BUFFER = ThreadLocal.withInitial(() ->
            java.nio.ByteBuffer.allocateDirect(16 * 4).order(java.nio.ByteOrder.nativeOrder()).asFloatBuffer());

    public static <T extends VehicleEntity> void renderModel(BBModel model,
                                                             T entity, float time,
                                                             ModelPartRenderHandler<T> modelPartRenderer,
                                                             float red, float green, float blue, float alpha) {
        for (BBObject object : model.root) {
            renderObject(model, object, entity, time, modelPartRenderer, red, green, blue, alpha);
        }
    }

    /**
     * Apply transformations, animations, and callbacks, and render the object.
     * Transform order matches upstream BBModelRenderer.renderObject exactly.
     */
    public static <T extends VehicleEntity> void renderObject(BBModel model, BBObject object,
                                                             T entity, float time,
                                                             ModelPartRenderHandler<T> modelPartRenderer,
                                                             float red, float green, float blue, float alpha) {
        GlStateManager.pushMatrix();
        GlStateManager.translate(object.origin.x(), object.origin.y(), object.origin.z());

        // Apply animations
        if (!model.animations.isEmpty()) {
            BBAnimation animation = model.animations.get(0);
            if (animation.hasAnimator(object.uuid)) {
                Vector3f position = animation.sample(object.uuid, BBAnimator.Channel.POSITION, time);
                position.mul(1.0f / 16.0f);
                GlStateManager.translate(position.x(), position.y(), position.z());

                Vector3f rotation = animation.sample(object.uuid, BBAnimator.Channel.ROTATION, time);
                rotation.mul(1.0f / 180.0f * (float) Math.PI);
                applyRotation(Utils.fromXYZ(rotation));

                Vector3f scale = animation.sample(object.uuid, BBAnimator.Channel.SCALE, time);
                GlStateManager.scale(scale.x(), scale.y(), scale.z());
            }
        }

        // Apply object rotation
        applyRotation(Utils.fromXYZ(object.rotation));

        // Apply additional, complex animations
        if (object instanceof BBBone && modelPartRenderer != null) {
            modelPartRenderer.animate(object.name, entity, time);
        }

        // The bone's origin is only used during transformation
        if (object instanceof BBBone) {
            GlStateManager.translate(-object.origin.x(), -object.origin.y(), -object.origin.z());
        }

        // Render the object
        if (modelPartRenderer == null
            || !modelPartRenderer.render(object.name, model, object, entity, time, modelPartRenderer)) {
            renderObjectInner(model, object, entity, time, modelPartRenderer, red, green, blue, alpha);
        }

        GlStateManager.popMatrix();
    }

    /** Render the object without applying transformations, animations, or callbacks. */
    public static <T extends VehicleEntity> void renderObjectInner(BBModel model, BBObject object,
                                                                  T entity, float time,
                                                                  ModelPartRenderHandler<T> modelPartRenderer,
                                                                  float red, float green, float blue, float alpha) {
        if (object instanceof BBFaceContainer) {
            BBFaceContainer cube = (BBFaceContainer) object;
            TextureProvider provider = modelPartRenderer == null
                    ? DEFAULT_TEXTURE_PROVIDER : modelPartRenderer.getTextureProvider();
            renderFaces(cube, lightFor(entity), red, green, blue, alpha, provider);
        } else if (object instanceof BBBone) {
            BBBone bone = (BBBone) object;
            boolean shouldRender = bone.visibility;
            if (bone.name.equals("lod0")) {
                shouldRender = entity.isWithinParticleRange();
            } else if (bone.name.equals("lod1")) {
                shouldRender = !entity.isWithinParticleRange();
            }

            if (shouldRender) {
                for (BBObject child : bone.children) {
                    renderObject(model, child, entity, time, modelPartRenderer, red, green, blue, alpha);
                }
            }
        }
    }

    public static void renderFaces(BBFaceContainer cube, int light,
                                   float red, float green, float blue, float alpha,
                                   TextureProvider provider) {
        FloatBuffer matrixBuffer = MATRIX_BUFFER.get();
        // LWJGL2 glGetFloat leaves the buffer position at 16 after writing; the
        // ThreadLocal buffer must be cleared before every query or the next
        // render throws "Number of remaining buffer elements is 0, must be at
        // least 16" in BufferChecks.checkBuffer.
        matrixBuffer.clear();
        GL11.glGetFloat(GL11.GL_MODELVIEW_MATRIX, matrixBuffer);
        matrixBuffer.rewind();
        float[] m = new float[16];
        matrixBuffer.get(m);

        // Upper-left 3x3 of the column-major modelview matrix for normals.
        Matrix3f normalMatrix = new Matrix3f().set(new float[]{
                m[0], m[1], m[2],
                m[4], m[5], m[6],
                m[8], m[9], m[10]
        });

        GlStateManager.setActiveTexture(OpenGlHelper.defaultTexUnit);
        GlStateManager.enableTexture2D();
        GlStateManager.enableLighting();
        GlStateManager.enableAlpha();
        GlStateManager.alphaFunc(516, 0.1f);
        GlStateManager.color(1.0f, 1.0f, 1.0f, 1.0f);
        // 1.12.2 has no GlStateManager.isCullEnabled(); read the GL state and restore it
        // so one cube's cull setting never leaks into subsequent renders.
        boolean previousCull = GL11.glIsEnabled(GL11.GL_CULL_FACE);
        boolean wantedCull = cube.enableCulling();
        if (wantedCull != previousCull) {
            if (wantedCull) {
                GlStateManager.enableCull();
            } else {
                GlStateManager.disableCull();
            }
        }

        int colorR = Math.max(0, Math.min(255, (int) (red * 255.0f)));
        int colorG = Math.max(0, Math.min(255, (int) (green * 255.0f)));
        int colorB = Math.max(0, Math.min(255, (int) (blue * 255.0f)));
        int colorA = Math.max(0, Math.min(255, (int) (alpha * 255.0f)));
        int lightU = light & 0xFFFF;
        int lightV = light >>> 16;
        OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, lightU, lightV);

        try {
            Tessellator tessellator = Tessellator.getInstance();
            BufferBuilder buffer = tessellator.getBuffer();
            for (BBFace face : cube.getFaces()) {
                ResourceLocation texture = provider != null ? provider.getTexture(cube, face) : BANNER_BASE;
                Minecraft.getMinecraft().getTextureManager().bindTexture(texture != null ? texture : BANNER_BASE);
                buffer.begin(GL11.GL_QUADS, MODEL_FORMAT);
                for (int i = 0; i < 4; i++) {
                    BBFace.BBVertex v = face.vertices[i];
                    float x = m[0] * v.x + m[4] * v.y + m[8] * v.z + m[12];
                    float y = m[1] * v.x + m[5] * v.y + m[9] * v.z + m[13];
                    float z = m[2] * v.x + m[6] * v.y + m[10] * v.z + m[14];
                    Vector3f n = normalMatrix.transform(v.nx, v.ny, v.nz, new Vector3f());
                    if (n.lengthSquared() > 1e-8f) {
                        n.normalize();
                    }
                    // UVs are emitted verbatim: see class Javadoc on 1.12.2 V convention.
                    buffer.pos(x, y, z)
                            .tex(v.u, v.v)
                            .lightmap(lightU, lightV)
                            .color(colorR, colorG, colorB, colorA)
                            .normal(n.x, n.y, n.z)
                            .endVertex();
                }
                tessellator.draw();
            }
        } finally {
            if (wantedCull != previousCull) {
                if (previousCull) {
                    GlStateManager.enableCull();
                } else {
                    GlStateManager.disableCull();
                }
            }
        }
    }

    /** Renders a banner face with the base dye colour and any 1.12.2 pattern overlays. */
    public static void renderBanner(BBFaceContainer cube, int light, boolean isBanner,
                                    EnumDyeColor baseColor, List<BannerPattern> patterns,
                                    List<EnumDyeColor> colors) {
        GlStateManager.pushMatrix();
        GlStateManager.enableBlend();
        GlStateManager.tryBlendFuncSeparate(GlStateManager.SourceFactor.SRC_ALPHA,
                GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA,
                GlStateManager.SourceFactor.ONE, GlStateManager.DestFactor.ZERO);

        if (cube instanceof BBObject) {
            BBObject object = (BBObject) cube;
            GlStateManager.translate(object.origin.x(), object.origin.y(), object.origin.z());
        }

        float[] base = baseColor.getColorComponentValues();
        renderBannerTexture(cube, light, BANNER_BASE, base[0], base[1], base[2]);

        int count = Math.min(patterns.size(), colors.size());
        for (int i = 0; i < count; i++) {
            BannerPattern pattern = patterns.get(i);
            if (pattern == null || !pattern.hasPattern()) {
                continue;
            }
            float[] c = colors.get(i).getColorComponentValues();
            ResourceLocation location = new ResourceLocation("minecraft",
                    "textures/entity/banner/" + pattern.getFileName() + ".png");
            renderBannerTexture(cube, light, location, c[0], c[1], c[2]);
        }

        GlStateManager.disableBlend();
        GlStateManager.blendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
        GlStateManager.popMatrix();
    }

    private static void renderBannerTexture(BBFaceContainer cube, int light, ResourceLocation texture,
                                            float r, float g, float b) {
        Minecraft.getMinecraft().getTextureManager().bindTexture(texture);
        renderFaces(cube, light, r, g, b, 1.0f, (container, face) -> texture);
    }

    public static void renderSailObject(BBMesh cube, float time,
                                        float red, float green, float blue, float alpha) {
        renderSailObject(cube, time, red, green, blue, alpha, 0.025f, 0.0f);
    }

    public static void renderSailObject(BBMesh cube, float time,
                                        float red, float green, float blue, float alpha,
                                        float distanceScale, float baseScale) {
        FloatBuffer matrixBuffer = MATRIX_BUFFER.get();
        // LWJGL2 glGetFloat leaves the buffer position at 16 after writing; the
        // ThreadLocal buffer must be cleared before every query or the next
        // render throws "Number of remaining buffer elements is 0, must be at
        // least 16" in BufferChecks.checkBuffer.
        matrixBuffer.clear();
        GL11.glGetFloat(GL11.GL_MODELVIEW_MATRIX, matrixBuffer);
        matrixBuffer.rewind();
        float[] m = new float[16];
        matrixBuffer.get(m);
        Matrix3f normalMatrix = new Matrix3f().set(new float[]{
                m[0], m[1], m[2],
                m[4], m[5], m[6],
                m[8], m[9], m[10]
        });

        GlStateManager.setActiveTexture(OpenGlHelper.defaultTexUnit);
        GlStateManager.enableTexture2D();
        GlStateManager.enableLighting();
        GlStateManager.enableAlpha();
        GlStateManager.alphaFunc(516, 0.1f);
        boolean previousCull = GL11.glIsEnabled(GL11.GL_CULL_FACE);
        if (previousCull) {
            GlStateManager.disableCull();
        }
        GlStateManager.color(1.0f, 1.0f, 1.0f, 1.0f);

        int light = FULL_LIGHT;
        OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, light & 0xFFFF, light >>> 16);
        try {
            Tessellator tessellator = Tessellator.getInstance();
            BufferBuilder buffer = tessellator.getBuffer();
            for (BBFace face : cube.getFaces()) {
                ResourceLocation texture = face.texture != null ? face.texture.location : BANNER_BASE;
                Minecraft.getMinecraft().getTextureManager().bindTexture(texture);
                buffer.begin(GL11.GL_QUADS, MODEL_FORMAT);
                for (int i = 0; i < 4; i++) {
                    BBFace.BBVertex v = face.vertices[i];
                    float distance = Math.max(Math.max(Math.abs(v.x), Math.abs(v.y)), Math.abs(v.z));
                    double angle = (v.x + v.z + v.y * 0.25) * 4.0 + time * 4.0;
                    double scale = distanceScale * distance + baseScale;
                    float wx = (float) ((Math.cos(angle) + Math.cos(angle * 1.7)) * scale);
                    float wz = (float) ((Math.sin(angle) + Math.sin(angle * 1.7)) * scale);
                    float vx = v.x + wx;
                    float vy = v.y;
                    float vz = v.z + wz;
                    float x = m[0] * vx + m[4] * vy + m[8] * vz + m[12];
                    float y = m[1] * vx + m[5] * vy + m[9] * vz + m[13];
                    float z = m[2] * vx + m[6] * vy + m[10] * vz + m[14];
                    Vector3f n = normalMatrix.transform(v.nx, v.ny, v.nz, new Vector3f());
                    if (n.lengthSquared() > 1e-8f) {
                        n.normalize();
                    }
                    buffer.pos(x, y, z)
                            .tex(v.u, v.v)
                            .lightmap(light & 0xFFFF, light >>> 16)
                            .color((int) (red * 255), (int) (green * 255), (int) (blue * 255), (int) (alpha * 255))
                            .normal(n.x, n.y, n.z)
                            .endVertex();
                }
                tessellator.draw();
            }
        } finally {
            if (previousCull) {
                GlStateManager.enableCull();
            }
        }
    }

    /** Converts a JOML-compatible quaternion rotation into a GlStateManager.rotate call. */
    public static void applyRotation(Axis.Rotation rotation) {
        if (rotation == null || rotation.quaternion == null) {
            return;
        }
        Quaternionf q = rotation.quaternion;
        float w = Math.max(-1.0f, Math.min(1.0f, q.w));
        float s = (float) Math.sqrt(Math.max(0.0f, 1.0f - w * w));
        if (s < 1e-6f) {
            return;
        }
        float angleDegrees = (float) (2.0 * Math.acos(w) * (180.0 / Math.PI));
        GlStateManager.rotate(angleDegrees, q.x / s, q.y / s, q.z / s);
    }
}
