package immersive_aircraft.client.gui;

import immersive_aircraft.client.hud.HudCanvas;
import immersive_aircraft.entity.EngineVehicle;
import immersive_aircraft.entity.inventory.slots.SlotDescription;

import java.util.HashMap;
import java.util.Map;

/** 1.12.2 port of upstream client/gui/SlotRenderer.java. */
public class SlotRenderer {
    private static final Map<String, Renderer> RENDERERS = new HashMap<>();

    public static void register(String type, Renderer renderer) {
        RENDERERS.put(type, renderer);
    }

    static {
        register("inventory", (screen, context, slot, mouseX, mouseY, delta) ->
                screen.drawImage(context, screen.getX() + slot.x() - 1, screen.getY() + slot.y() - 1, 284, 0, 18, 18));
        register("default", (screen, context, slot, mouseX, mouseY, delta) ->
                screen.drawImage(context, screen.getX() + slot.x() - 3, screen.getY() + slot.y() - 3, 262, 0, 22, 22));
        register("boiler", (screen, context, slot, mouseX, mouseY, delta) -> {
            screen.drawImage(context, screen.getX() + slot.x() - 4, screen.getY() + slot.y() - 18, 318, 0, 24, 39);
            if (screen.getMenu().getVehicle() instanceof EngineVehicle
                    && ((EngineVehicle) screen.getMenu().getVehicle()).getFuelUtilization() > 0.0) {
                screen.drawImage(context, screen.getX() + slot.x() - 4, screen.getY() + slot.y() - 18, 318 + 30, 0, 24, 39);
            }
        });
        register("weapon", new BasicRenderer(262, 22));
        register("upgrade", new BasicRenderer(262, 22 * 2));
        register("banner", new BasicRenderer(262, 22 * 3));
        register("dye", new BasicRenderer(262, 22 * 4));
        register("booster", new BasicRenderer(262, 22 * 5));
        register("torch", new BasicRenderer(262, 22 * 6));
    }

    public static Renderer get(String type) {
        Renderer renderer = RENDERERS.get(type);
        return renderer != null ? renderer : RENDERERS.get("default");
    }

    public static class BasicRenderer implements Renderer {
        final int u, v;

        public BasicRenderer(int u, int v) {
            this.u = u;
            this.v = v;
        }

        @Override
        public void render(GuiVehicle screen, HudCanvas context, SlotDescription slot,
                           int mouseX, int mouseY, float delta) {
            if (screen.getMenu().getVehicle().getInventory().getStackInSlot(slot.index()).isEmpty()) {
                screen.drawImage(context, screen.getX() + slot.x() - 3, screen.getY() + slot.y() - 3, u, v, 22, 22);
            } else {
                screen.drawImage(context, screen.getX() + slot.x() - 3, screen.getY() + slot.y() - 3, 262, 0, 22, 22);
            }
        }
    }

    public interface Renderer {
        void render(GuiVehicle screen, HudCanvas context, SlotDescription slot,
                    int mouseX, int mouseY, float delta);
    }
}
