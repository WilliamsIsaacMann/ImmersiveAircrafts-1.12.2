package immersive_aircraft.client.render.entity.renderer;

import immersive_aircraft.client.render.entity.renderer.utils.BBModelRenderer;
import immersive_aircraft.client.render.entity.renderer.utils.ModelPartRenderHandler;
import immersive_aircraft.entity.VehicleEntity;
import immersive_aircraft.resources.BBModelLoader;
import immersive_aircraft.resources.bbmodel.BBAnimationVariables;
import immersive_aircraft.resources.bbmodel.BBModel;
import immersive_aircraft.resources.bbmodel.BBObject;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.culling.ICamera;
import net.minecraft.client.renderer.entity.Render;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.MathHelper;

import javax.annotation.Nonnull;

/**
 * 1.12.2 port of upstream VehicleEntityRenderer.
 * Rotation order and animation time calculation match upstream exactly.
 */
public abstract class VehicleEntityRenderer<T extends VehicleEntity> extends Render<T> {
    private static final ResourceLocation INVALID_TEXTURE = new ResourceLocation("immersive_aircraft", "invalid");

    public VehicleEntityRenderer(RenderManager renderManager) {
        super(renderManager);
    }

    protected abstract ModelPartRenderHandler<T> getModel(T entity);

    protected abstract ResourceLocation getModelId();

    @Override
    public void doRender(T entity, double x, double y, double z, float yaw, float partialTicks) {
        GlStateManager.pushMatrix();
        GlStateManager.translate(x, y, z);

        // Rotation: -yaw, interpolated pitch, interpolated roll
        GlStateManager.rotate(-yaw, 0.0f, 1.0f, 0.0f);
        GlStateManager.rotate(getInterpolatedPitch(entity, partialTicks), 1.0f, 0.0f, 0.0f);
        GlStateManager.rotate(entity.getRoll(partialTicks), 0.0f, 0.0f, 1.0f);

        renderLocal(entity, yaw, partialTicks);

        GlStateManager.popMatrix();
    }

    /** Interpolated pitch; WP2 exposes getViewXRot, with prevRotationPitch fallback. */
    protected float getInterpolatedPitch(T entity, float partialTicks) {
        return entity.getViewXRot(partialTicks);
    }

    public void renderLocal(T entity, float yaw, float partialTicks) {
        // Hurt wobble (upstream VehicleEntityRenderer.renderLocal)
        float h = (float) entity.getHurtTime() - partialTicks;
        float j = entity.getDamageTaken() - partialTicks;
        if (j < 0.0f) {
            j = 0.0f;
        }
        if (h > 0.0f) {
            GlStateManager.rotate(MathHelper.sin(h) * h * j / 10.0f * entity.getHurtDir(), 1.0f, 0.0f, 0.0f);
        }

        // Updated animation variables
        float time = (entity.world.getTotalWorldTime() % 24000L + partialTicks) / 20.0f;
        BBAnimationVariables.set("time", time);
        entity.setAnimationVariables(partialTicks);

        // Render model
        BBModel bbModel = BBModelLoader.MODELS.get(getModelId());
        if (bbModel != null) {
            float health = entity.getHealth();
            float r = health * 0.6f + 0.4f;
            float g = health * 0.4f + 0.6f;
            float b = health * 0.4f + 0.6f;
            GlStateManager.color(1.0f, 1.0f, 1.0f, 1.0f);
            BBModelRenderer.renderModel(bbModel, entity, time, getModel(entity), r, g, b, 1.0f);
        }
    }

    public void renderOptionalObject(String name, BBModel model, T entity, float time) {
        renderOptionalObject(name, model, entity, time, 1.0f, 1.0f, 1.0f, 1.0f);
    }

    public void renderOptionalObject(String name, BBModel model, T entity, float time,
                                     float red, float green, float blue, float alpha) {
        BBObject object = model.objectsByName.get(name);
        if (object != null) {
            BBModelRenderer.renderObject(model, object, entity, time, null, red, green, blue, alpha);
        }
    }

    @Override
    public boolean shouldRender(T entity, ICamera camera, double x, double y, double z) {
        if (!entity.isInRangeToRenderDist(x * x + y * y + z * z)) {
            return false;
        }
        AxisAlignedBB box = entity.getBoundingBoxForCulling().grow(getCullingBoundingBoxInflation());
        return camera.isBoundingBoxInFrustum(box);
    }

    protected double getCullingBoundingBoxInflation() {
        return 1.0;
    }

    @Override
    @Nonnull
    protected ResourceLocation getEntityTexture(@Nonnull T entity) {
        // BBModelRenderer binds each face's own texture; never override it with getEntityTexture.
        return INVALID_TEXTURE;
    }
}
