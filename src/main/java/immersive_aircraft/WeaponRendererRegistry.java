package immersive_aircraft;

import immersive_aircraft.entity.InventoryVehicleEntity;
import immersive_aircraft.entity.weapon.Weapon;
import immersive_aircraft.util.math.Matrix4f;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.texture.TextureManager;
import net.minecraft.util.ResourceLocation;
import org.lwjgl.opengl.GL11;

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
     * Default renderer: places a textured quad at the weapon's mount offset,
     * rotated by the turret animation angles, using the bbmodel's entity texture.
     */
    public static class SimpleWeaponRenderer implements WeaponRenderer {
        public final ResourceLocation texture;
        private final float size;

        public SimpleWeaponRenderer(String name) {
            this(Main.locate("textures/entity/" + name + ".png"), 0.5f);
        }

        public SimpleWeaponRenderer(ResourceLocation texture) {
            this(texture, 0.5f);
        }

        public SimpleWeaponRenderer(ResourceLocation texture, float size) {
            this.texture = texture;
            this.size = size;
        }

        public ResourceLocation getModelId() {
            return texture;
        }

        @Override
        public void render(InventoryVehicleEntity vehicle, Weapon weapon, float time) {
            Matrix4f mount = weapon.getMount().transform();
            net.minecraft.client.renderer.GlStateManager.pushMatrix();
            try {
                net.minecraft.client.renderer.GlStateManager.enableTexture2D();
                net.minecraft.client.renderer.GlStateManager.color(1.0f, 1.0f, 1.0f, 1.0f);
                net.minecraft.client.renderer.GlStateManager.translate(mount.m30, mount.m31, mount.m32);
                float yaw = Weapon.getAnimationVariable("turret_yaw");
                float pitch = Weapon.getAnimationVariable("turret_pitch");
                float roll = Weapon.getAnimationVariable("turret_roll");
                if (yaw != 0.0f) {
                    net.minecraft.client.renderer.GlStateManager.rotate(yaw, 0.0f, 1.0f, 0.0f);
                }
                if (pitch != 0.0f) {
                    net.minecraft.client.renderer.GlStateManager.rotate(pitch, 1.0f, 0.0f, 0.0f);
                }
                if (roll != 0.0f) {
                    net.minecraft.client.renderer.GlStateManager.rotate(roll, 0.0f, 0.0f, 1.0f);
                }

                TextureManager textureManager = Minecraft.getMinecraft().getTextureManager();
                textureManager.bindTexture(texture);

                float h = size * 0.5f;
                Tessellator tessellator = Tessellator.getInstance();
                BufferBuilder buffer = tessellator.getBuffer();
                buffer.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_TEX);
                buffer.pos(-h, -h, 0.0).tex(0.0, 1.0).endVertex();
                buffer.pos(h, -h, 0.0).tex(1.0, 1.0).endVertex();
                buffer.pos(h, h, 0.0).tex(1.0, 0.0).endVertex();
                buffer.pos(-h, h, 0.0).tex(0.0, 0.0).endVertex();
                tessellator.draw();
            } finally {
                net.minecraft.client.renderer.GlStateManager.popMatrix();
            }
        }
    }
}
