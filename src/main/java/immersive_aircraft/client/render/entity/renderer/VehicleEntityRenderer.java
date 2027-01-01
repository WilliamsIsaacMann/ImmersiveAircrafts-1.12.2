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

        // Visual-only damage wobble: deterministic smooth roll/pitch/yaw jitter that grows
        // with structural damage, is exactly zero at full health, and only plays while the
        // damaged aircraft is airborne (never shaking a plane sitting on the ground).
        float damage = 1.0f - MathHelper.clamp(entity.getHealth(), 0.0f, 1.0f);
        if (damage > 0.001f && !entity.onGround) {
            double t = (entity.world.getTotalWorldTime() + partialTicks) / 20.0;
            float rollWobble = (float) (damage * 4.5 * (Math.sin(t * 7.3) + 0.35 * Math.sin(t * 11.7)));
            float pitchWobble = (float) (damage * 2.0 * Math.sin(t * 5.1 + 1.2));
            float yawWobble = (float) (damage * 1.2 * Math.sin(t * 3.7 + 0.6));
            GlStateManager.rotate(yawWobble, 0.0f, 1.0f, 0.0f);
            GlStateManager.rotate(pitchWobble, 1.0f, 0.0f, 0.0f);
            GlStateManager.rotate(rollWobble, 0.0f, 0.0f, 1.0f);
        }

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
            // Damage appearance comes from real-time pixel/face damage (DamageAppearance and
            // DamageTextureManager), not from a blanket health-driven vertex darkening.
            GlStateManager.color(1.0f, 1.0f, 1.0f, 1.0f);
            BBModelRenderer.renderModel(bbModel, entity, time, getModel(entity), 1.0f, 1.0f, 1.0f, 1.0f);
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
        // 1.12.2 RenderGlobal.renderEntities passes the interpolated position of the render view
        // entity (absolute world coordinates, NOT camera-relative): vanilla Render.shouldRender
        // forwards x/y/z to entity.isInRangeToRender3d(x, y, z), which subtracts the entity's
        // own position internally. Treating (x, y, z) as a squared distance from the entity
        // (the old x*x + y*y + z*z) culled the plane whenever it was more than ~92 blocks from
        // world origin (e.g. at x=314, z=801: 741k > (1.45*64)^2 = 8612), making a placed
        // biplane invisible unless the local player was riding it (RenderGlobal bypasses
        // shouldRender for entities isRidingOrBeingRiddenBy(player)).
        if (!entity.isInRangeToRender3d(x, y, z)) {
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
