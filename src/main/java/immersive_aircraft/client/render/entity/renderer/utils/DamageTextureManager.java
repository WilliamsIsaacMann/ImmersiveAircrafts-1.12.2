package immersive_aircraft.client.render.entity.renderer.utils;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.renderer.texture.TextureManager;
import net.minecraft.client.renderer.texture.TextureUtil;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import javax.annotation.Nonnull;
import java.awt.image.BufferedImage;
import java.io.InputStream;

/**
 * Generates and caches the five real-time damage-stage textures for the biplane.
 *
 * <p>Called lazily from the 1.12.2 client render path. The pristine PNG is read once,
 * {@link DamageAppearance#applyDamage(BufferedImage, int)} derives four damaged
 * variants, and each is uploaded through a {@link DynamicTexture} registered with
 * Minecraft's {@link TextureManager}. Any failure falls back to the pristine texture
 * so rendering never crashes.</p>
 */
@SideOnly(Side.CLIENT)
public final class DamageTextureManager {
    private static final Logger LOGGER = LogManager.getLogger("immersive_aircraft");
    private static final String PRISTINE_PATH = "/assets/immersive_aircraft/textures/entity/biplane.png";
    public static final ResourceLocation PRISTINE_TEXTURE =
            new ResourceLocation("immersive_aircraft", "textures/entity/biplane.png");

    private static final ResourceLocation[] STAGE_TEXTURES = new ResourceLocation[DamageAppearance.STAGE_COUNT];
    private static final DynamicTexture[] UPLOADED = new DynamicTexture[DamageAppearance.STAGE_COUNT];
    private static boolean initialized;

    private DamageTextureManager() {
    }

    /** Returns the stage texture for the given normalized vehicle health. */
    @Nonnull
    public static synchronized ResourceLocation textureFor(float health) {
        return textureForStage(DamageAppearance.stageFor(health));
    }

    /** Returns the cached texture for an explicit damage stage 0..4. */
    @Nonnull
    public static synchronized ResourceLocation textureForStage(int stage) {
        int s = Math.max(0, Math.min(DamageAppearance.STAGE_COUNT - 1, stage));
        if (!initialized) {
            initialize();
        }
        ResourceLocation rl = STAGE_TEXTURES[s];
        return rl != null ? rl : PRISTINE_TEXTURE;
    }

    private static void initialize() {
        initialized = true;
        try {
            BufferedImage pristine = readPristine();
            if (pristine == null) {
                LOGGER.warn("[immersive_aircraft] damage appearance pristine texture missing: {}", PRISTINE_PATH);
                return;
            }
            TextureManager manager = Minecraft.getMinecraft().getTextureManager();
            for (int stage = 0; stage < DamageAppearance.STAGE_COUNT; stage++) {
                BufferedImage image = stage == 0
                        ? pristine : DamageAppearance.applyDamage(pristine, stage);
                DynamicTexture dynamic = new DynamicTexture(image);
                ResourceLocation rl = new ResourceLocation(
                        "immersive_aircraft", "textures/entity/biplane_damage_" + stage + ".png");
                manager.loadTexture(rl, dynamic);
                UPLOADED[stage] = dynamic;
                STAGE_TEXTURES[stage] = rl;
            }
            LOGGER.info("[immersive_aircraft] damage appearance textures generated: 5 stages ({}), pristine={}",
                    DamageAppearance.STAGE_COUNT, PRISTINE_TEXTURE);
        } catch (Throwable t) {
            LOGGER.warn("[immersive_aircraft] damage appearance texture generation failed; using pristine", t);
        }
    }

    private static BufferedImage readPristine() throws Exception {
        InputStream in = DamageTextureManager.class.getResourceAsStream(PRISTINE_PATH);
        if (in == null) {
            return null;
        }
        try (InputStream stream = in) {
            return TextureUtil.readBufferedImage(stream);
        }
    }
}
