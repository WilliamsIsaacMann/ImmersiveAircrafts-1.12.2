package immersive_aircraft.client.render.entity.renderer.utils;

import immersive_aircraft.resources.bbmodel.BBFace;
import immersive_aircraft.resources.bbmodel.BBFaceContainer;
import immersive_aircraft.resources.bbmodel.BBModel;
import immersive_aircraft.resources.bbmodel.BBObject;
import net.minecraft.entity.Entity;
import net.minecraft.util.ResourceLocation;

import java.util.HashMap;
import java.util.Map;

/**
 * Provides a way to override animations, rendering and face textures of model parts.
 * 1.12.2 port of upstream ModelPartRenderHandler.
 */
public class ModelPartRenderHandler<T extends Entity> {
    private final Map<String, ModelPartRenderer<T>> objects = new HashMap<>();
    private BBModelRenderer.TextureProvider textureProvider = BBModelRenderer.DEFAULT_TEXTURE_PROVIDER;

    public ModelPartRenderHandler<T> add(String id, ModelPartRenderer.AnimationConsumer<T> animationConsumer) {
        return add(id, animationConsumer, null);
    }

    public ModelPartRenderHandler<T> add(String id, ModelPartRenderer.RenderConsumer<T> renderConsumer) {
        return add(id, null, renderConsumer);
    }

    public ModelPartRenderHandler<T> add(String id,
                                         ModelPartRenderer.AnimationConsumer<T> animationConsumer,
                                         ModelPartRenderer.RenderConsumer<T> renderConsumer) {
        ModelPartRenderer<T> o = new ModelPartRenderer<>(id, animationConsumer, renderConsumer);
        objects.put(o.id, o);
        return this;
    }

    public Map<String, ModelPartRenderer<T>> getObjects() {
        return objects;
    }

    public void animate(String name, T entity, float time) {
        ModelPartRenderer<T> o = objects.get(name);
        if (o != null && o.animationConsumer != null) {
            o.animationConsumer.run(entity, 0, time);
        }
    }

    public boolean render(String name, BBModel model, BBObject object, T entity, float time, ModelPartRenderHandler<T> handler) {
        ModelPartRenderer<T> o = objects.get(name);
        if (o != null && o.renderConsumer != null) {
            o.renderConsumer.run(model, object, entity, time, handler);
            return true;
        }
        return false;
    }

    public ModelPartRenderHandler<T> textureProvider(BBModelRenderer.TextureProvider provider) {
        this.textureProvider = provider != null ? provider : BBModelRenderer.DEFAULT_TEXTURE_PROVIDER;
        return this;
    }

    public BBModelRenderer.TextureProvider getTextureProvider() {
        return textureProvider;
    }

    /** Helper used by custom providers to obtain the original face texture. */
    public static ResourceLocation defaultTexture(BBFaceContainer container, BBFace face) {
        return BBModelRenderer.DEFAULT_TEXTURE_PROVIDER.getTexture(container, face);
    }
}
