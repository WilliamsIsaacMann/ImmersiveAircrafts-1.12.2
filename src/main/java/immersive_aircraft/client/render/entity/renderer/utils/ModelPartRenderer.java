package immersive_aircraft.client.render.entity.renderer.utils;

import immersive_aircraft.resources.bbmodel.BBModel;
import immersive_aircraft.resources.bbmodel.BBObject;
import net.minecraft.entity.Entity;

/**
 * 1.12.2 port of upstream ModelPartRenderer (Java 8 class instead of a record).
 * Rendering happens against the current fixed-function GL matrix stack.
 */
public class ModelPartRenderer<T extends Entity> {
    public final String id;
    public final AnimationConsumer<T> animationConsumer;
    public final RenderConsumer<T> renderConsumer;

    public ModelPartRenderer(String id, AnimationConsumer<T> animationConsumer, RenderConsumer<T> renderConsumer) {
        this.id = id;
        this.animationConsumer = animationConsumer;
        this.renderConsumer = renderConsumer;
    }

    public interface AnimationConsumer<T> {
        void run(T entity, float yaw, float time);
    }

    public interface RenderConsumer<T extends Entity> {
        void run(BBModel model, BBObject object, T entity, float time, ModelPartRenderHandler<T> handler);
    }
}
