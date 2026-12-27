package immersive_aircraft.client.render.entity.renderer;

import immersive_aircraft.client.ColorUtils;
import immersive_aircraft.client.render.entity.renderer.utils.BBModelRenderer;
import immersive_aircraft.entity.DyeableVehicleEntity;
import immersive_aircraft.resources.bbmodel.BBModel;
import immersive_aircraft.resources.bbmodel.BBObject;
import net.minecraft.client.renderer.entity.RenderManager;

/** 1.12.2 port of upstream DyeableVehicleEntityRenderer. */
public abstract class DyeableVehicleEntityRenderer<T extends DyeableVehicleEntity> extends VehicleEntityRenderer<T> {
    public DyeableVehicleEntityRenderer(RenderManager renderManager) {
        super(renderManager);
    }

    public void renderUndyed(BBModel model, BBObject object, T entity, float time) {
        if (entity.getDyeColor() < 0) {
            BBModelRenderer.renderObjectInner(model, object, entity, time, null, 1.0f, 1.0f, 1.0f, 1.0f);
        }
    }

    public void renderDyed(BBModel model, BBObject object, T entity, float time, boolean highlight, boolean hideWhenUndyed) {
        if (entity.getDyeColor() < 0 && hideWhenUndyed) {
            return;
        }
        int color = highlight ? entity.getHighlightColor() : entity.getBodyColor();
        float[] rgb = ColorUtils.hexToDecimalRGB(color);
        BBModelRenderer.renderObjectInner(model, object, entity, time, null, rgb[0], rgb[1], rgb[2], 1.0f);
    }
}
