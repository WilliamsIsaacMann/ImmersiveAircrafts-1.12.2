package immersive_aircraft.client.gui;

import immersive_aircraft.Main;
import immersive_aircraft.client.hud.HudCanvas;
import immersive_aircraft.entity.inventory.slots.SlotDescription;
import immersive_aircraft.screen.VehicleScreenHandler;
import immersive_aircraft.util.Rect2iCommon;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.inventory.GuiContainer;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.entity.player.InventoryPlayer;
import net.minecraft.inventory.Slot;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.text.ITextComponent;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** 1.12.2 port of upstream client/gui/VehicleScreen.java (AbstractContainerScreen -> GuiContainer). */
public class GuiVehicle extends GuiContainer {
    private static final ResourceLocation TEXTURE = Main.locate("textures/gui/container/inventory.png");

    public static final int TITLE_HEIGHT = 10;
    public static final int BASE_HEIGHT = 86;

    public int containerSize;

    private final HudCanvas canvas;

    public GuiVehicle(VehicleScreenHandler handler, InventoryPlayer playerInventory) {
        super(handler);
        this.containerSize = handler.getVehicle().getInventoryDescription().getHeight();
        this.xSize = 176;
        this.ySize = BASE_HEIGHT + containerSize + TITLE_HEIGHT * 2;
        this.canvas = new HudCanvas(Minecraft.getMinecraft(), 0, 0);
    }

    public VehicleScreenHandler getMenu() {
        return (VehicleScreenHandler) this.inventorySlots;
    }

    public int getX() {
        return guiLeft;
    }

    public int getY() {
        return guiTop;
    }

    public void drawImage(HudCanvas context, int x, int y, int u, int v, int w, int h) {
        context.blit(TEXTURE, x, y, u, v, w, h, 512, 256);
    }

    /**
     * Upstream VehicleScreen.drawRectangle uses the modern 11-argument GuiGraphics.blit
     * overload for the edges and the centre, which STRETCHES the 16x16 tile texture across
     * the region. The 1.12.2 port previously used the 1:1 region blit with the full edge
     * length, which sampled pixels outside the 16x16 tile and rendered garbage frame art.
     */
    protected void drawRectangle(HudCanvas context, int x, int y, int w, int h) {
        if (w <= 0 || h <= 0) {
            return;
        }
        // corners (16x16, drawn unstretched)
        drawImage(context, x, y, 176, 0, 16, 16);
        drawImage(context, x + w - 16, y, 176 + 32, 0, 16, 16);
        drawImage(context, x + w - 16, y + h - 16, 176 + 32, 32, 16, 16);
        drawImage(context, x, y + h - 16, 176, 32, 16, 16);

        if (w > 32) {
            // top/bottom edges: the 16x16 edge tile stretched across the span
            context.blitStretched(TEXTURE, x + 16, y, w - 32, 16, 176 + 16, 0, 16, 16, 512, 256);
            context.blitStretched(TEXTURE, x + 16, y + h - 16, w - 32, 16, 176 + 16, 32, 16, 16, 512, 256);
        }
        if (h > 32) {
            // left/right edges
            context.blitStretched(TEXTURE, x, y + 16, 16, h - 32, 176, 16, 16, 16, 512, 256);
            context.blitStretched(TEXTURE, x + w - 16, y + 16, 16, h - 32, 176 + 32, 16, 16, 16, 512, 256);
        }
        if (w > 32 && h > 32) {
            // centre tile stretched over the whole inner area
            context.blitStretched(TEXTURE, x + 16, y + 16, w - 32, h - 32, 176 + 16, 16, 16, 16, 512, 256);
        }
    }

    @Override
    protected void drawGuiContainerBackgroundLayer(float partialTicks, int mouseX, int mouseY) {
        GlStateManager.color(1.0f, 1.0f, 1.0f, 1.0f);

        drawImage(canvas, guiLeft, guiTop, 0, 0, xSize, containerSize + TITLE_HEIGHT * 2);
        drawImage(canvas, guiLeft, guiTop + containerSize + TITLE_HEIGHT * 2 - 4,
                0, 222 - BASE_HEIGHT, xSize, BASE_HEIGHT);

        for (Rect2iCommon rectangle : getMenu().getVehicle().getInventoryDescription().getRectangles()) {
            drawRectangle(canvas, guiLeft + rectangle.getX(), guiTop + rectangle.getY(),
                    rectangle.getWidth(), rectangle.getHeight());
        }

        GlStateManager.color(1.0f, 1.0f, 1.0f, 1.0f);
        for (SlotDescription slot : getMenu().getVehicle().getInventoryDescription().getSlots()) {
            SlotRenderer.get(slot.type()).render(this, canvas, slot, mouseX, mouseY, partialTicks);
        }
    }

    @Override
    protected void drawGuiContainerForegroundLayer(int mouseX, int mouseY) {
        String title = getMenu().getVehicle().getDisplayName().getFormattedText();
        fontRenderer.drawString(title, (xSize - fontRenderer.getStringWidth(title)) / 2, 6, 0x404040);
        fontRenderer.drawString(Minecraft.getMinecraft().player.inventory.getDisplayName().getFormattedText(),
                8, containerSize + TITLE_HEIGHT, 0x404040);
    }

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        this.drawDefaultBackground();
        super.drawScreen(mouseX, mouseY, partialTicks);

        Slot hovered = getSlotUnderMouse();
        if (hovered != null && !hovered.getHasStack()
                && hovered.inventory == getMenu().getVehicle().getInventory()) {
            List<SlotDescription> descriptions = getMenu().getVehicle().getInventoryDescription().getSlots();
            if (hovered.getSlotIndex() < descriptions.size()) {
                Optional<List<ITextComponent>> tooltip = descriptions.get(hovered.getSlotIndex()).getToolTip();
                if (tooltip.isPresent()) {
                    List<String> lines = new ArrayList<>();
                    for (ITextComponent component : tooltip.get()) {
                        lines.add(component.getFormattedText());
                    }
                    drawHoveringText(lines, mouseX, mouseY, fontRenderer);
                }
            }
        }
    }

    @Override
    protected boolean hasClickedOutside(int mouseX, int mouseY, int guiLeftIn, int guiTopIn) {
        if (!super.hasClickedOutside(mouseX, mouseY, guiLeftIn, guiTopIn)) {
            return false;
        }
        for (Rect2iCommon rectangle : getMenu().getVehicle().getInventoryDescription().getRectangles()) {
            if (mouseX > rectangle.getX() + guiLeftIn
                    && mouseX < rectangle.getX() + rectangle.getWidth() + guiLeftIn
                    && mouseY > rectangle.getY() + guiTopIn
                    && mouseY < rectangle.getY() + rectangle.getHeight() + guiTopIn) {
                return false;
            }
        }
        return true;
    }

}
