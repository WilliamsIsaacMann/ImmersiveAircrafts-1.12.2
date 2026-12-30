package immersive_aircraft;

import immersive_aircraft.client.render.entity.renderer.utils.BBModelRenderer;
import immersive_aircraft.entity.InventoryVehicleEntity;
import immersive_aircraft.entity.weapon.Weapon;
import immersive_aircraft.resources.BBModelLoader;
import immersive_aircraft.resources.bbmodel.BBModel;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.util.ResourceLocation;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.FloatBuffer;
import java.util.HashMap;
import java.util.Map;

/**
 * 1.12.2 port of upstream WeaponRendererRegistry.java.
 * The nested {@link WeaponRenderer} interface exposes the render signature
 * agreed with the client/render work package:
 * {@code render(InventoryVehicleEntity, Weapon, float)}.
 */
public final class WeaponRendererRegistry {
    public static final Map<ResourceLocation, WeaponRenderer> REGISTRY = new HashMap<>();

    static {
        register(Main.locate("rotary_cannon"), new SimpleWeaponRenderer("rotary_cannon"));
        register(Main.locate("heavy_crossbow"), new SimpleWeaponRenderer("heavy_crossbow"));
        register(Main.locate("telescope"), new SimpleWeaponRenderer("telescope"));
        register(Main.locate("bomb_bay"), new SimpleWeaponRenderer("bomb_bay"));
    }

    private WeaponRendererRegistry() {
    }

    public static void register(ResourceLocation id, WeaponRenderer renderer) {
        REGISTRY.put(id, renderer);
    }

    public static void bootstrap() {
        // Renderers are registered in the static initializer.
    }

    public static WeaponRenderer get(Weapon weapon) {
        if (weapon == null || weapon.getStack() == null || weapon.getStack().isEmpty()) {
            return null;
        }
        ResourceLocation id = weapon.getStack().getItem().getRegistryName();
        return id == null ? null : REGISTRY.get(id);
    }

    @FunctionalInterface
    public interface WeaponRenderer {
        void render(InventoryVehicleEntity vehicle, Weapon weapon, float time);
    }

    /**
     * Default renderer: matches upstream SimpleWeaponRenderer + WeaponRenderer.render
     * by applying the weapon mount transform and rendering the full BBModel with its
     * animation variables (no flat quad fallback).
     */
    public static class SimpleWeaponRenderer implements WeaponRenderer {
        /** Model id in {@link BBModelLoader#MODELS} (e.g. {@code immersive_aircraft:rotary_cannon}). */
        public final ResourceLocation modelId;

        public SimpleWeaponRenderer(String name) {
            this(Main.locate(name));
        }

        public SimpleWeaponRenderer(ResourceLocation id) {
            this.modelId = normalizeModelId(id);
        }

        /** Kept for API compatibility; BBModel supplies its own geometry scale. */
        public SimpleWeaponRenderer(ResourceLocation id, float unusedSize) {
            this(id);
        }

        /** Maps "objects/&lt;name&gt;.bbmodel" to the MODELS key "&lt;name&gt;". */
        private static ResourceLocation normalizeModelId(ResourceLocation id) {
            String path = id.getPath();
            if (path.startsWith("objects/") && path.endsWith(".bbmodel")) {
                return new ResourceLocation(id.getNamespace(),
                        path.substring("objects/".length(), path.length() - ".bbmodel".length()));
            }
            return id;
        }

        public ResourceLocation getModelId() {
            return modelId;
        }

        @Override
        public void render(InventoryVehicleEntity vehicle, Weapon weapon, float partialTicks) {
            BBModel model = BBModelLoader.MODELS.get(getModelId());
            if (model == null || vehicle == null || vehicle.world == null) {
                return;
            }

            FloatBuffer matrix = ByteBuffer.allocateDirect(16 * 4)
                    .order(ByteOrder.nativeOrder()).asFloatBuffer();
            matrix.put(weapon.getMount().transform().get(new float[16]));
            matrix.rewind();

            GlStateManager.pushMatrix();
            try {
                GlStateManager.multMatrix(matrix);
                // Upstream InventoryVehicleRenderer passes tickDelta (partialTicks) as the
                // weapon renderer's "time": WeaponRenderer.render calls
                // weapon.setAnimationVariables(entity, time) and
                // BBModelRenderer.renderModel(..., time, ...) with that value, and
                // RotaryCannon/Telescope use tickDelta = time % 1.0f to interpolate the
                // rotational manager between the previous and current tick. Passing world
                // seconds here made pitch/yaw/roll cycle once per second (weapon jitter).
                weapon.setAnimationVariables(vehicle, partialTicks);
                BBModelRenderer.renderModel(model, vehicle, partialTicks, null, 1.0f, 1.0f, 1.0f, 1.0f);
            } finally {
                GlStateManager.popMatrix();
            }
        }
    }
}
