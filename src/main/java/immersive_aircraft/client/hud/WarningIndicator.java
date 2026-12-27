package immersive_aircraft.client.hud;

import immersive_aircraft.client.OverlayRenderer;
import immersive_aircraft.entity.EngineVehicle;
import net.minecraft.client.Minecraft;
import net.minecraft.init.SoundEvents;
import net.minecraft.util.SoundEvent;

import java.util.EnumMap;

import static immersive_aircraft.client.hud.Colors.*;

/** 1.12.2 port of upstream hud/WarningIndicator.java. */
public class WarningIndicator implements Indicator {
    public static final WarningIndicator INSTANCE = new WarningIndicator();

    private boolean miniHUD = false;
    private boolean cWarning = false;
    private boolean cMsl = false;

    public EnumMap<EngineVehicle.Cautions, Boolean> cMap = new EnumMap<>(EngineVehicle.Cautions.class);

    public WarningIndicator() {
        for (EngineVehicle.Cautions c : EngineVehicle.Cautions.values()) {
            cMap.put(c, false);
        }
    }

    private static float notePitch(int note) {
        return (float) Math.pow(2.0, (note - 12) / 12.0);
    }

    private static void playLocal(EngineVehicle aircraft, SoundEvent sound, int note) {
        aircraft.world.playSound(
                aircraft.posX, aircraft.posY + aircraft.height * 0.5, aircraft.posZ,
                sound, aircraft.getSoundCategory(), 1.0f, notePitch(note), false);
    }

    @Override
    public void update(Minecraft client, EngineVehicle aircraft) {
        if (!aircraft.world.isRemote || client.isGamePaused()) {
            return;
        }

        if (aircraft.mslWarning > 0) {
            if (OverlayRenderer.INSTANCE.tick % 10 == 0) {
                cMsl = !cMsl;
            }
            if (OverlayRenderer.INSTANCE.tick % 5 == 0) {
                playLocal(aircraft, SoundEvents.BLOCK_NOTE_PLING, 24);
                playLocal(aircraft, SoundEvents.BLOCK_NOTE_PLING, 22);
            }
        } else {
            cMsl = false;
        }

        if (aircraft.mainWarning > 0) {
            if (OverlayRenderer.INSTANCE.tick % 10 == 0) {
                cWarning = !cWarning;
                if (!cMsl) {
                    playLocal(aircraft, SoundEvents.BLOCK_NOTE_HAT, cWarning ? 16 : 24);
                }
            }
        } else {
            cWarning = false;
        }

        for (EngineVehicle.Cautions c : EngineVehicle.Cautions.values()) {
            if (aircraft.cautions.get(c) != null && aircraft.cautions.get(c) > 0) {
                if (OverlayRenderer.INSTANCE.tick % 15 == 0) {
                    cMap.put(c, !Boolean.TRUE.equals(cMap.get(c)));
                }
                if (aircraft.mainWarning == 0 && aircraft.mslWarning == 0 && OverlayRenderer.INSTANCE.tick % 60 == 0) {
                    playLocal(aircraft, SoundEvents.BLOCK_NOTE_HAT, 5);
                }
            } else {
                cMap.put(c, false);
            }
        }
    }

    @Override
    public void drawDashboard(HudCanvas context, Minecraft client, int baseX, int baseY, EngineVehicle aircraft, int color) {
        miniHUD = true;
        drawHUD(context, client, baseX, baseY - 18, 100, aircraft, color, null);
        miniHUD = false;
    }

    @Override
    public void drawHUD(HudCanvas context, Minecraft client, int baseX, int baseY, int width, EngineVehicle aircraft, int color, int[] edge) {
        if (cMsl) {
            if (edgeCheck(edge, context.stringWidth("[MISSILE]") / 4, context.lineHeight() / 2, baseX + 1, baseY)) {
                StringDrawer.drawString8(context, client, "[MISSILE]", baseX + 1, baseY, color, miniHUD);
            }
        } else if (cWarning) {
            if (edgeCheck(edge, context.stringWidth("[WARNING]") / 4, context.lineHeight() / 2, baseX + 1, baseY)) {
                StringDrawer.drawString8(context, client, "[WARNING]", baseX + 1, baseY, color, miniHUD);
            }
        }
        if (!cMap.containsValue(true)) {
            return;
        }
        StringBuilder builder = new StringBuilder();
        cMap.forEach((caution, v) -> {
            if (Boolean.TRUE.equals(v)) {
                builder.append('[').append(caution.name().toUpperCase().replace('_', ' ')).append(']');
            }
        });
        String s = builder.toString();
        if (edgeCheck(edge, context.stringWidth(s) / 4, context.lineHeight() / 2, baseX + 1, baseY)) {
            StringDrawer.drawString2(context, client, s, baseX + 1, baseY, color, miniHUD);
        }
    }

    @Override
    public void drawDials(HudCanvas context, Minecraft client, int baseX, int baseY, int scale, EngineVehicle aircraft) {
        // dial 29x75
        context.fill(baseX - 14, baseY - 37, baseX + 14 + 1, baseY + 37 + 1, colorBG);

        // border
        context.fill(baseX - 14, baseY - 37, baseX + 14 + 1, baseY - 35, colorFG);
        context.fill(baseX - 14, baseY - 37, baseX - 12, baseY + 37 + 1, colorFG);
        context.fill(baseX - 14, baseY + 35 + 1, baseX + 14 + 1, baseY + 37 + 1, colorFG);
        context.fill(baseX + 12 + 1, baseY - 37, baseX + 14 + 1, baseY + 37 + 1, colorFG);
        OverlayRenderer.drawScrew(context, baseX, baseY - 32, 1, true, colorFG);
        OverlayRenderer.drawScrew(context, baseX, baseY + 32, 1, false, colorFG);

        // caution lamp
        context.fill(baseX - 11, baseY - 26, baseX + 11 + 1, baseY - 6 + 1, colorFG);
        context.fill(baseX - 10, baseY - 25, baseX + 10 + 1, baseY - 7 + 1, cWarning ? colorLt1 : colorLt0);
        StringDrawer.drawString5(context, client, "MAIN", baseX + 2, baseY - 16, colorLt3, false);
        context.fill(baseX - 11, baseY - 2, baseX + 11 + 1, baseY + 10 + 1, colorFG);
        context.fill(baseX - 10, baseY - 1, baseX + 10 + 1, baseY + 9 + 1,
                Boolean.TRUE.equals(cMap.get(EngineVehicle.Cautions.VOID)) ? colorLt2 : colorLt0);
        StringDrawer.drawString5(context, client, "VOID", baseX + 2, baseY + 4, colorLt3, false);
        context.fill(baseX - 11, baseY + 14, baseX + 11 + 1, baseY + 26 + 1, colorFG);
        context.fill(baseX - 10, baseY + 15, baseX + 10 + 1, baseY + 25 + 1,
                Boolean.TRUE.equals(cMap.get(EngineVehicle.Cautions.DAMAGED)) ? colorLt2 : colorLt0);
        StringDrawer.drawString5(context, client, "DMG", baseX + 2, baseY + 20, colorLt3, false);
    }
}
