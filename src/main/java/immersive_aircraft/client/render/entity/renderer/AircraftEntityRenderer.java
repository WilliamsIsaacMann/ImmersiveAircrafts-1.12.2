package immersive_aircraft.client.render.entity.renderer;

import immersive_aircraft.client.render.entity.renderer.utils.ModelPartRenderHandler;
import immersive_aircraft.entity.AircraftEntity;
import immersive_aircraft.util.math.Vector3f;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.entity.RenderManager;

/** 1.12.2 port of upstream AircraftEntityRenderer. */
public abstract class AircraftEntityRenderer<T extends AircraftEntity> extends InventoryVehicleRenderer<T> {
    public AircraftEntityRenderer(RenderManager renderManager) {
        super(renderManager);
    }

    // Because this is used in plugins, changing to generic T is no longer possible
    protected abstract ModelPartRenderHandler<T> getModel(AircraftEntity entity);

    @Override
    public void renderLocal(T entity, float yaw, float partialTicks) {
        // Wind effect while airborne
        Vector3f effect = entity.onGround ? new Vector3f() : entity.getWindEffect();
        GlStateManager.rotate(effect.z, 1.0f, 0.0f, 0.0f);
        GlStateManager.rotate(effect.x, 0.0f, 0.0f, 1.0f);

        super.renderLocal(entity, yaw, partialTicks);
    }

    @Override
    public void doRender(T entity, double x, double y, double z, float yaw, float partialTicks) {
        super.doRender(entity, x, y, z, yaw, partialTicks);
        // Trails are already in camera-relative world space; draw them at the
        // camera pose (before the entity's own rotation) like upstream's peek().
        entity.getTrails().forEach(TrailRenderer::render);
    }
}
