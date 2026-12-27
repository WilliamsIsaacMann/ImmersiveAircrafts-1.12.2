package immersive_aircraft.backport;

import net.minecraft.client.gui.inventory.GuiContainer;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.entity.player.InventoryPlayer;
import net.minecraft.inventory.IInventory;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

/**
 * Blast furnace GUI. Uses the vanilla furnace GUI sprite sheet for the flame,
 * progress arrow and slots (176x166), with the blast furnace title.
 */
@SideOnly(Side.CLIENT)
public class GuiBlastFurnace extends GuiContainer {
    private static final ResourceLocation FURNACE_GUI_TEXTURES =
            new ResourceLocation("minecraft:textures/gui/container/furnace.png");

    private final IInventory tileFurnace;

    public GuiBlastFurnace(InventoryPlayer playerInventory, IInventory furnaceInventory) {
        super(new ContainerBlastFurnace(playerInventory, furnaceInventory));
        tileFurnace = furnaceInventory;
        xSize = 176;
        ySize = 166;
    }

    @Override
    protected void drawGuiContainerForegroundLayer(int mouseX, int mouseY) {
        String title = tileFurnace.hasCustomName() ? tileFurnace.getName() : "Blast Furnace";
        fontRenderer.drawString(title, xSize / 2 - fontRenderer.getStringWidth(title) / 2, 6, 0x404040);
        fontRenderer.drawString(
                net.minecraft.client.resources.I18n.format("container.inventory"), 8, ySize - 96 + 2, 0x404040);
    }

    @Override
    protected void drawGuiContainerBackgroundLayer(float partialTicks, int mouseX, int mouseY) {
        GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
        mc.getTextureManager().bindTexture(FURNACE_GUI_TEXTURES);
        int left = (width - xSize) / 2;
        int top = (height - ySize) / 2;
        drawTexturedModalRect(left, top, 0, 0, xSize, ySize);

        if (isBurning()) {
            int flameHeight = getBurnLeftScaled(13);
            drawTexturedModalRect(left + 56 + 12 - flameHeight, top + 36 + 14 - flameHeight,
                    176, 14 - flameHeight, flameHeight + 1, 14);
        }
        int arrowWidth = getCookProgressScaled(24);
        drawTexturedModalRect(left + 79, top + 34, 176, 14, arrowWidth + 1, 16);
    }

    private boolean isBurning() {
        int burnTime = tileFurnace.getField(0);
        return burnTime > 0;
    }

    private int getCookProgressScaled(int pixels) {
        int cook = tileFurnace.getField(2);
        int total = tileFurnace.getField(3);
        return total != 0 && cook != 0 ? cook * pixels / total : 0;
    }

    private int getBurnLeftScaled(int pixels) {
        int current = tileFurnace.getField(1);
        if (current == 0) current = TileEntityBlastFurnace.SMELT_TIME;
        int burn = tileFurnace.getField(0);
        return burn * pixels / current;
    }

    /** Static helper matching TileEntityFurnace.isBurning(IInventory). */
    public static boolean isBurningInventory(IInventory inventory) {
        return inventory.getField(0) > 0;
    }
}
