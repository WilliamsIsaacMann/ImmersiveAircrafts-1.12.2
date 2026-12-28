package immersive_aircraft.backport;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.client.event.EntityViewRenderEvent;
import net.minecraftforge.client.event.RenderGameOverlayEvent;
import net.minecraftforge.fml.common.FMLCommonHandler;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import org.lwjgl.opengl.GL11;

/**
 * Client-side behaviour for the backported spyglass: FOV zoom and scope overlay.
 */
@SideOnly(Side.CLIENT)
public class BackportEvents {
    private static final ResourceLocation SPYGLASS_OVERLAY =
            new ResourceLocation(BackportMod.MODID, "textures/items/spyglass_overlay.png");
    /** Matches vanilla 1.21.1 SpyglassItem.FOV_MULTIPLIER (0.1F). */
    private static final float SPYGLASS_FOV_FACTOR = 0.10F;

    private static boolean scoped;

    public static boolean isScoped() {
        return scoped;
    }

    public static void setScoped(boolean value) {
        if (FMLCommonHandler.instance().getEffectiveSide() == Side.CLIENT) {
            scoped = value;
        }
    }

    public static void reset() {
        scoped = false;
    }

    @SubscribeEvent
    public void onFovModifier(EntityViewRenderEvent.FOVModifier event) {
        if (!scoped || event.getEntity() == null) return;
        event.setFOV(event.getFOV() * SPYGLASS_FOV_FACTOR);
    }

    @SubscribeEvent
    public void onRenderOverlay(RenderGameOverlayEvent.Post event) {
        if (!scoped || event.getType() != RenderGameOverlayEvent.ElementType.ALL) return;
        if (FMLCommonHandler.instance().getEffectiveSide() != Side.CLIENT) return;
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.player == null || mc.world == null) return;

        mc.getTextureManager().bindTexture(SPYGLASS_OVERLAY);
        net.minecraft.client.renderer.GlStateManager.enableBlend();
        net.minecraft.client.renderer.GlStateManager.tryBlendFuncSeparate(
                GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, 1, 0);
        net.minecraft.client.renderer.GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
        Gui.drawScaledCustomSizeModalRect(0, 0, 0.0F, 0.0F, 256, 256,
                event.getResolution().getScaledWidth(),
                event.getResolution().getScaledHeight(), 256.0F, 256.0F);
        net.minecraft.client.renderer.GlStateManager.disableBlend();
    }

    @SubscribeEvent
    public void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !scoped) return;
        if (FMLCommonHandler.instance().getEffectiveSide() != Side.CLIENT) return;
        Minecraft mc = Minecraft.getMinecraft();
        EntityPlayer player = mc.player;
        if (player == null || mc.world == null) {
            scoped = false;
            return;
        }
        ItemStack held = player.getHeldItemMainhand();
        if (held.isEmpty() || held.getItem() != BackportMod.spyglass || player.isSneaking()) {
            scoped = false;
        }
    }
}
