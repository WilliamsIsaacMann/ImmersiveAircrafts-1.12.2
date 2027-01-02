package immersive_aircraft.client.render.entity.renderer.utils;

import immersive_aircraft.entity.VehicleEntity;
import immersive_aircraft.resources.bbmodel.*;
import immersive_aircraft.util.Utils;
import immersive_aircraft.util.math.Axis;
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
 * <p><b>Coordinate space:</b> {@link BufferBuilder#pos(double, double, double)}
 * takes LOCAL coordinates and the active GL modelview matrix transforms them
 * (and normals) automatically. Unlike modern {@code VertexConsumer.addVertex},
 * which receives view-space positions from {@code PoseStack#last().pose()},
 * 1.12.2 must NOT pre-transform vertices by GL_MODELVIEW_MATRIX — doing so
 * applies the entity/camera transform twice and renders the model somewhere
 * completely wrong.</p>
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

    /**
     * Combined light around the entity, in {@code World.getCombinedLight} packing
     * {@code (sky << 20) | (block << 4)}. Samples at the entity's eye height (as vanilla
     * {@code Entity.getBrightnessForRender} does) plus the center and two blocks above so
     * the model darkens in shadows/night and brightens near nearby light sources.
     *
     * <p>Only positions inside loaded chunks are sampled. 1.12.2's
     * {@code World.getLightFor} returns the {@code EnumSkyBlock} default for unloaded chunks
     * (SKY = 15, BLOCK = 0). Including an unloaded trilinear corner therefore snapped the
     * aircraft to full brightness (or lost its torch light) for a frame while flying across a
     * chunk border whose neighbour was still generating/loading, making the plane flash.
     * Unloaded corners are skipped and the remaining weights renormalized.</p>
     */
    public static int lightFor(VehicleEntity entity) {
        if (entity == null || entity.world == null) {
            return FULL_LIGHT;
        }
        // Trilinearly interpolate the surrounding light field at fractional coordinates so the
        // aircraft's own brightness changes smoothly as it flies rather than snapping block-by-block.
        int eye = smoothLight(entity, entity.posX, entity.posY + entity.getEyeHeight(), entity.posZ);
        int center = smoothLight(entity, entity.posX, entity.posY, entity.posZ);
        int above = smoothLight(entity, entity.posX, entity.posY + entity.getEyeHeight() + 2.0, entity.posZ);
        int sky = 0;
        int block = 0;
        boolean valid = false;
        if (eye >= 0) {
            sky = Math.max(sky, (eye >>> 20) & 0xF);
            block = Math.max(block, (eye >>> 4) & 0xF);
            valid = true;
        }
        if (center >= 0) {
            sky = Math.max(sky, (center >>> 20) & 0xF);
            block = Math.max(block, (center >>> 4) & 0xF);
            valid = true;
        }
        if (above >= 0) {
            sky = Math.max(sky, (above >>> 20) & 0xF);
            block = Math.max(block, (above >>> 4) & 0xF);
            valid = true;
        }
        if (!valid) {
            // The entity itself is always in a loaded chunk while rendered; if every sample was
            // somehow unloaded keep the model neutral instead of using the unloaded sky default.
            return 0;
        }
        return (sky << 20) | (block << 4);
    }

    /** Returns packed light, or -1 when no corner of the sample cube is inside a loaded chunk. */
    private static int smoothLight(VehicleEntity entity, double x, double y, double z) {
        int x0 = net.minecraft.util.math.MathHelper.floor(x);
        int y0 = net.minecraft.util.math.MathHelper.floor(y);
        int z0 = net.minecraft.util.math.MathHelper.floor(z);
        float fx = (float) (x - x0);
        float fy = (float) (y - y0);
        float fz = (float) (z - z0);
        float sky = 0.0f;
        float block = 0.0f;
        float totalWeight = 0.0f;
        for (int dx = 0; dx <= 1; dx++) {
            float wx = dx == 0 ? 1.0f - fx : fx;
            for (int dy = 0; dy <= 1; dy++) {
                float wy = dy == 0 ? 1.0f - fy : fy;
                for (int dz = 0; dz <= 1; dz++) {
                    float w = wx * wy * (dz == 0 ? 1.0f - fz : fz);
                    if (w <= 0.0f) {
                        continue;
                    }
                    BlockPos pos = new BlockPos(x0 + dx, y0 + dy, z0 + dz);
                    if (!entity.world.isBlockLoaded(pos)) {
                        continue;
                    }
                    int packed = entity.world.getCombinedLight(pos, 0);
                    sky += ((packed >>> 20) & 0xF) * w;
                    block += ((packed >>> 4) & 0xF) * w;
                    totalWeight += w;
                }
            }
        }
        if (totalWeight <= 0.0f) {
            return -1;
        }
        int skyLevel = Math.min(15, Math.max(0, Math.round(sky / totalWeight)));
        int blockLevel = Math.min(15, Math.max(0, Math.round(block / totalWeight)));
        return (skyLevel << 20) | (blockLevel << 4);
    }

    @FunctionalInterface
    public interface TextureProvider {
        /** Returns a texture override for a face, or null to use face.texture.location. */
        ResourceLocation getTexture(BBFaceContainer container, BBFace face);
    }

    public static final TextureProvider DEFAULT_TEXTURE_PROVIDER = (container, face) ->
            face.texture != null ? face.texture.location : BANNER_BASE;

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
            int damageStage = DamageAppearance.stageFor(entity.getHealth());
            String objectName = object instanceof BBObject ? ((BBObject) object).name : object.getName();
            renderFaces(cube, lightFor(entity), red, green, blue, alpha, provider, damageStage, objectName);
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
        renderFaces(cube, light, red, green, blue, alpha, provider, 0, null);
    }

    /**
     * Renders a face container with real-time damage appearance: missing panel faces are
     * skipped, the biplane texture is swapped for the matching damage-stage variant, and
     * each face's vertex RGB is tinted by its deterministic soot factor. Coordinates,
     * UVs, lightmap axes and GL state restoration are identical to the undamaged path.
     */
    public static void renderFaces(BBFaceContainer cube, int light,
                                   float red, float green, float blue, float alpha,
                                   TextureProvider provider, int damageStage, String objectName) {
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
            int faceIndex = 0;
            for (BBFace face : cube.getFaces()) {
                DamageAppearance.FaceDamage faceDamage =
                        DamageAppearance.faceDamage(damageStage, objectName, faceIndex++);
                if (faceDamage.hidden) {
                    continue;
                }
                ResourceLocation texture = provider != null ? provider.getTexture(cube, face) : BANNER_BASE;
                if (isBiplaneTexture(texture)) {
                    texture = DamageTextureManager.textureForStage(damageStage);
                }
                Minecraft.getMinecraft().getTextureManager().bindTexture(texture != null ? texture : BANNER_BASE);
                int sootScale = clampByte((int) ((1.0f - faceDamage.soot) * 255.0f));
                int faceR = (colorR * sootScale) / 255;
                int faceG = (colorG * sootScale) / 255;
                int faceB = (colorB * sootScale) / 255;
                buffer.begin(GL11.GL_QUADS, MODEL_FORMAT);
                for (int i = 0; i < 4; i++) {
                    BBFace.BBVertex v = face.vertices[i];
                    // Local coordinates/normals: GL applies the active modelview matrix.
                    // UVs are emitted verbatim: see class Javadoc on 1.12.2 V convention.
                    buffer.pos(v.x, v.y, v.z)
                            .tex(v.u, v.v)
                            .lightmap(lightV, lightU)
                            .color(faceR, faceG, faceB, colorA)
                            .normal(v.nx, v.ny, v.nz)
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


    private static boolean isBiplaneTexture(ResourceLocation texture) {
        return texture != null
                && "immersive_aircraft".equals(texture.getNamespace())
                && "textures/entity/biplane.png".equals(texture.getPath());
    }

    private static int clampByte(int value) {
        return Math.max(0, Math.min(255, value));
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
                    buffer.pos(v.x + wx, v.y, v.z + wz)
                            .tex(v.u, v.v)
                            .lightmap(light >>> 16, light & 0xFFFF)
                            .color((int) (red * 255), (int) (green * 255), (int) (blue * 255), (int) (alpha * 255))
                            .normal(v.nx, v.ny, v.nz)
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
