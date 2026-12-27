package immersive_aircraft.client.hud;

import immersive_aircraft.client.OverlayRenderer;
import immersive_aircraft.entity.EngineVehicle;
import net.minecraft.client.Minecraft;
import net.minecraft.util.math.Vec3d;

import java.util.Iterator;
import java.util.stream.IntStream;

import static immersive_aircraft.client.hud.Colors.*;

/** 1.12.2 port of upstream hud/SpeedIndicator.java. */
public class SpeedIndicator implements Indicator {
    public static final SpeedIndicator INSTANCE = new SpeedIndicator();

    private Vec3d lastSpeed = new Vec3d(0, 0, 0);
    private Vec3d iSpeed = new Vec3d(0, 0, 0);
    private Vec3d iSpeedRt = new Vec3d(0, 0, 0);
    private Vec3d mSpeed = new Vec3d(0, 0, 0);
    private Vec3d dir = new Vec3d(0, 0, 0);

    private static final int widthHalf = 100;
    private static final int bHeightHalf = 35;

    @Override
    public void update(Minecraft client, EngineVehicle aircraft) {
        Vec3d speed = aircraft.getSpeedVector().scale(20.0d);
        dir = Vec3d.fromPitchYaw(aircraft.getRotationVector());
        if (!speed.equals(lastSpeed)) {
            iSpeed = speed.add(HudCanvas.reverse(lastSpeed));
            iSpeedRt = iSpeed.scale(-1 / 30.0f);
            lastSpeed = speed;
        }
        if (iSpeed.add(iSpeedRt).dotProduct(iSpeed) > 0) {
            iSpeed = iSpeed.add(iSpeedRt);
        } else {
            iSpeed = new Vec3d(0, 0, 0);
            iSpeedRt = new Vec3d(0, 0, 0);
        }
        mSpeed = lastSpeed.add(HudCanvas.reverse(iSpeed));
    }

    @Override
    public void drawDashboard(HudCanvas context, Minecraft client, int baseX, int baseY, EngineVehicle aircraft, int color) {
        StringDrawer.drawString1(context, client, String.format("AS %2.1f", lastSpeed.dotProduct(dir)), baseX - widthHalf, baseY, color, true);
    }

    @Override
    public void drawHUD(HudCanvas context, Minecraft client, int baseX, int baseY, int width, EngineVehicle aircraft, int color, int[] edge) {
        for (int i = -bHeightHalf; i < bHeightHalf; i += 5) {
            if (edgeCheck(edge, 2, baseX - 3, baseY + i * width / 100)) {
                OverlayRenderer.renderLine(context, baseX - 3, baseY + i * width / 100 - 1, baseX - 3, baseY + (i + 5) * width / 100 + 1, color);
            }
        }
        if (edgeCheck(edge, 5, baseX, baseY)) {
            StringDrawer.drawString6(context, client, "AS", baseX - 10, baseY - context.lineHeight(), color, false);
            StringDrawer.drawString6(context, client, String.format("[%2.1f}-", lastSpeed.dotProduct(dir)), baseX, baseY, color, false);
        }
        int iz = (int) (mSpeed.dotProduct(dir) * 10);
        int nearest1_10 = Math.floorDiv(iz, 10);
        Iterator<Integer> it = IntStream.range(nearest1_10 - 5, nearest1_10 + 6).iterator();
        while (it.hasNext()) {
            int v = it.next();
            String vp = v % 10 == 0 ? v == nearest1_10 ? "─" : '·' + String.valueOf(v / 10) + '·' : v % 5 == 0 ? "─" : "-";
            int yy = baseY + (iz - v * 10) * width / 100;
            if (edgeCheck(edge, 5, baseX, yy)) {
                StringDrawer.drawString6(context, client, vp, baseX, yy, color, false);
            }
        }
    }

    @Override
    public void drawDials(HudCanvas context, Minecraft client, int baseX, int baseY, int scale, EngineVehicle aircraft) {
        // dial 55x55
        context.fill(baseX - 27 * scale, baseY - 27 * scale, baseX + 27 * scale + 1, baseY + 27 * scale + 1, colorBG);

        Vec3d scale0 = new Vec3d(0, 25 * scale, 0);
        Vec3d scale1 = new Vec3d(0, 22 * scale, 0);
        Vec3d scale2 = new Vec3d(0, 20 * scale, 0);
        Vec3d scale3 = new Vec3d(0, 16 * scale, 0);
        for (int i = 0; i < 60; i += 1) {
            float angle = -(float) Math.toRadians(6.0f * i);
            Vec3d sa = HudCanvas.zRot(scale0, angle);
            Vec3d sb = i % 10 == 0 ? HudCanvas.zRot(scale2, angle) : HudCanvas.zRot(scale1, angle);
            OverlayRenderer.renderLine(context, baseX + (int) sa.x, baseY + (int) sa.y, baseX + (int) sb.x, baseY + (int) sb.y, colorFG);
            if (i % 10 == 0) {
                Vec3d sc = HudCanvas.zRot(scale3, angle);
                StringDrawer.drawString5(context, client, String.valueOf(i / 10), baseX + (int) sc.x + 2, baseY + (int) sc.y - 1, colorFG, false);
            }
        }
        int iz = (int) (mSpeed.dotProduct(dir) * 10);

        // hands
        float angle = -(float) Math.toRadians(iz * 0.6f);
        Vec3d h1 = HudCanvas.zRot(scale1, angle);
        OverlayRenderer.renderLine(context, baseX, baseY, baseX + (int) h1.x, baseY + (int) h1.y, colorHD1, false, true);

        OverlayRenderer.drawDialOutline(context, baseX, baseY, scale);

        if (scale > 1) {
            StringDrawer.drawString9(context, client, "AS", baseX + 20 * scale + 1, baseY + 25 * scale + 1, colorFG, false);
        } else {
            {
                // A
                int x = baseX + 13, y = baseY + 26;
                context.fill(x, y - 4, x + 1, y, colorFG);
                context.fill(x + 1, y - 5, x + 2, y - 4, colorFG);
                context.fill(x + 2, y - 4, x + 3, y, colorFG);
                context.fill(x + 1, y - 3, x + 2, y - 2, colorFG);
            }
            {
                // S
                int x = baseX + 16, y = baseY + 26;
                context.fill(x + 1, y - 5, x + 3, y - 4, colorFG);
                context.fill(x, y - 4, x + 1, y - 3, colorFG);
                context.fill(x + 1, y - 3, x + 2, y - 2, colorFG);
                context.fill(x + 2, y - 3, x + 3, y - 1, colorFG);
                context.fill(x, y - 1, x + 2, y, colorFG);
            }
        }

        // out of range lamp
        context.fill(baseX - 3 * scale, baseY - 3 * scale, baseX + 3 * scale + 1, baseY + 3 * scale + 1, colorFG);
        context.fill(baseX - 2 * scale, baseY - 2 * scale, baseX + 2 * scale + 1, baseY + 2 * scale + 1, iz >= 0 && iz < 600 ? colorLt0 : colorLt1);
    }
}
