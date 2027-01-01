package immersive_aircraft.client;

import immersive_aircraft.Main;
import immersive_aircraft.entity.AircraftEntity;
import immersive_aircraft.entity.AirplaneEntity;
import immersive_aircraft.entity.VehicleEntity;
import immersive_aircraft.item.upgrade.VehicleStat;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.lwjgl.opengl.GL11;

/**
 * 1.12.2 port of upstream MouseFlight.java.
 * Mouse steering is toggled with the MOUSE_CONTROL key, free look is a hold,
 * and yaw/pitch errors steer the aircraft using the exact upstream constants.
 */
@SideOnly(Side.CLIENT)
public final class MouseFlight {
    public static final float CROSSHAIR_HEIGHT = 0.33f;
    public static final ResourceLocation NOSE_CURSOR = Main.locate("textures/gui/sprites/hud/flight_nose.png");

    private static final float STEERING_ANGLE = 20.0f;
    private static final float LOOK_AHEAD_TICKS = 8.0f;
    private static final float DEG_TO_RAD = (float) (Math.PI / 180.0);
    private static final float RAD_TO_DEG = (float) (180.0 / Math.PI);

    private static AircraftEntity aircraft;
    private static boolean enabled;
    private static boolean freeLooking;
    private static float targetYaw;
    private static float targetPitch;

    private MouseFlight() {
    }

    public static void tick() {
        Minecraft client = Minecraft.getMinecraft();
        EntityPlayerSP player = client.player;

        AircraftEntity current = null;
        if (player != null && player.getLowestRidingEntity() instanceof AircraftEntity) {
            AircraftEntity vehicle = (AircraftEntity) player.getLowestRidingEntity();
            if (vehicle.adaptPlayerRotation && vehicle.getControllingPassenger() == player) {
                current = vehicle;
            }
        }

        if (current != aircraft) {
            if (enabled && player != null && player.getLowestRidingEntity() == aircraft) {
                setEnabled(player, false);
            }
            enabled = false;
            freeLooking = false;
            aircraft = current;
        }

        boolean acceptsInput = client.currentScreen == null && client.inGameHasFocus;
        while (KeyBindings.consumeClick(KeyBindings.mouseControl)) {
            if (aircraft == null || !acceptsInput || player == null) {
                continue;
            }

            setEnabled(player, !enabled);
            client.ingameGUI.getChatGUI().printChatMessage(new net.minecraft.util.text.TextComponentTranslation(
                enabled ? "immersive_aircraft.mouse_control_enabled" : "immersive_aircraft.mouse_control_disabled",
                KeyBindings.freeLook.getDisplayName()));
        }

        if (!enabled || !acceptsInput || player == null) {
            return;
        }

        boolean looking = AircraftInput.strength(KeyBindings.freeLook) > 0;
        if (freeLooking && !looking) {
            setView(player, targetYaw, targetPitch);
        }

        freeLooking = looking;
        if (!freeLooking) {
            targetYaw = player.rotationYaw;
            targetPitch = player.rotationPitch;
        }
    }

    private static void setEnabled(EntityPlayerSP player, boolean value) {
        Minecraft client = Minecraft.getMinecraft();
        enabled = value;
        freeLooking = false;

        float tickDelta = Main.frameTime;
        float yawOffset = aircraft.getViewYRot(tickDelta) - aircraft.rotationYaw;
        // Upstream MouseFlight.setEnabled folds aircraft pitch into player.rotationPitch,
        // which 1.12.2 clamps to +/-90 and loses large tilts. First-person pitch/roll are
        // instead applied unclamped in ClientMain.onCameraSetup from the vehicle's own
        // interpolated attitude, so only the camera-pitch view offset belongs here.
        float viewOffset = getCameraPitchOffset();
        if (client.gameSettings.thirdPersonView == 2) {
            viewOffset = -viewOffset;
        }
        float sign = enabled ? 1.0f : -1.0f;
        setView(player, player.rotationYaw + sign * yawOffset, player.rotationPitch - sign * viewOffset);

        targetYaw = player.rotationYaw;
        targetPitch = player.rotationPitch;
    }

    private static void setView(EntityPlayerSP player, float yaw, float pitch) {
        player.rotationYaw = yaw;
        player.prevRotationYaw = yaw;
        player.rotationPitch = MathHelper.clamp(pitch, -90.0f, 90.0f);
        player.prevRotationPitch = player.rotationPitch;
        if (aircraft != null) {
            aircraft.onPassengerTurned(player);
        }
    }

    public static boolean isEnabled(VehicleEntity vehicle) {
        return enabled && aircraft == vehicle;
    }

    public static boolean isPiloting(VehicleEntity vehicle) {
        return aircraft != null && aircraft == vehicle;
    }

    public static boolean isEnabled() {
        return enabled;
    }

    public static float getCameraPitchOffset() {
        double fov = immersive_aircraft.ClientMain.getFov();
        return (float) (Math.atan((1.0 - 2.0 * CROSSHAIR_HEIGHT) * Math.tan(fov * DEG_TO_RAD * 0.5)) * RAD_TO_DEG);
    }

    public static float yawInput(VehicleEntity vehicle, float manualInput) {
        Minecraft client = Minecraft.getMinecraft();
        if (!isEnabled(vehicle) || manualInput != 0 || client.currentScreen != null || !client.inGameHasFocus) {
            return manualInput;
        }
        float speed = aircraft.getProperties().get(VehicleStat.YAW_SPEED);
        return steeringInput(-MathHelper.wrapDegrees(targetYaw - vehicle.rotationYaw), speed, vehicle.pressingInterpolatedX.getSmooth());
    }

    public static float pitchInput(VehicleEntity vehicle, float manualInput) {
        Minecraft client = Minecraft.getMinecraft();
        if (!isEnabled(vehicle) || !(vehicle instanceof AirplaneEntity) || vehicle.onGround || manualInput != 0
            || client.currentScreen != null || !client.inGameHasFocus) {
            return manualInput;
        }
        float speed = aircraft.getProperties().get(VehicleStat.PITCH_SPEED);
        return steeringInput(targetPitch - vehicle.rotationPitch, speed, vehicle.pressingInterpolatedZ.getSmooth());
    }

    private static float steeringInput(float error, float speed, float input) {
        return MathHelper.clamp((error - input * speed * LOOK_AHEAD_TICKS) / STEERING_ANGLE, -1.0f, 1.0f);
    }

    /**
     * Draws the vanilla 1.12.2 crosshair sprite (textures/gui/icons.png, 16x16 at u=0, v=0) at
     * the mouse-flight height (upstream GuiMixin renders the crosshair in third person too
     * while mouse flight is enabled, shifted by guiHeight * (CROSSHAIR_HEIGHT - 0.5)).
     */
    public static void renderShiftedCrosshair(ScaledResolution resolution, int shiftY) {
        Minecraft client = Minecraft.getMinecraft();
        int x = resolution.getScaledWidth() / 2 - 7;
        int y = resolution.getScaledHeight() / 2 - 7;
        float u = 16.0f / 256.0f;
        GlStateManager.enableBlend();
        GlStateManager.tryBlendFuncSeparate(GlStateManager.SourceFactor.SRC_ALPHA,
                GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA,
                GlStateManager.SourceFactor.ONE, GlStateManager.DestFactor.ZERO);
        GlStateManager.color(1.0f, 1.0f, 1.0f, 1.0f);
        client.getTextureManager().bindTexture(net.minecraft.client.gui.Gui.ICONS);
        Tessellator tessellator = Tessellator.getInstance();
        net.minecraft.client.renderer.BufferBuilder buffer = tessellator.getBuffer();
        buffer.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_TEX);
        buffer.pos(x, y + shiftY + 16, 0.0).tex(0.0, u).endVertex();
        buffer.pos(x + 16, y + shiftY + 16, 0.0).tex(u, u).endVertex();
        buffer.pos(x + 16, y + shiftY, 0.0).tex(u, 0.0).endVertex();
        buffer.pos(x, y + shiftY, 0.0).tex(0.0, 0.0).endVertex();
        tessellator.draw();
        GlStateManager.disableBlend();
        GlStateManager.color(1.0f, 1.0f, 1.0f, 1.0f);
    }

    /** Draws the inverted-colour flight-nose cursor at the aircraft's projected nose direction. */
    public static void render(ScaledResolution resolution, float partialTicks) {
        Minecraft client = Minecraft.getMinecraft();
        if (!enabled || aircraft == null || client.currentScreen != null || client.gameSettings.hideGUI) {
            return;
        }
        EntityPlayerSP player = client.player;
        if (player == null) {
            return;
        }

        double fov = immersive_aircraft.ClientMain.getFov();
        float focalLength = (float) (resolution.getScaledHeight() / (2.0 * Math.tan(fov * DEG_TO_RAD * 0.5)));
        float pitch = aircraft.getViewXRot(partialTicks);
        float yaw = aircraft.getViewYRot(partialTicks);
        Vec3d direction = Vec3d.fromPitchYaw(pitch, yaw);

        float camYaw = player.rotationYaw;
        float camPitch = player.rotationPitch;
        Vec3d forward = Vec3d.fromPitchYaw(camPitch, camYaw);
        Vec3d right = forward.crossProduct(new Vec3d(0.0, 1.0, 0.0)).normalize();
        Vec3d left = right.scale(-1.0);
        Vec3d up = right.crossProduct(forward).normalize();

        drawDirection(resolution, direction, forward, left, up, focalLength);
    }

    private static void drawDirection(ScaledResolution resolution, Vec3d direction, Vec3d forward, Vec3d left, Vec3d up, float focalLength) {
        float depth = (float) direction.dotProduct(forward);
        if (depth <= 0) {
            return;
        }

        float x = resolution.getScaledWidth() * 0.5f - (float) direction.dotProduct(left) * focalLength / depth;
        float y = resolution.getScaledHeight() * 0.5f - (float) direction.dotProduct(up) * focalLength / depth;
        if (x < 8 || y < 8 || x >= resolution.getScaledWidth() - 8 || y >= resolution.getScaledHeight() - 8) {
            return;
        }

        Minecraft client = Minecraft.getMinecraft();
        GlStateManager.enableBlend();
        GlStateManager.blendFunc(GL11.GL_ONE_MINUS_DST_COLOR, GL11.GL_ONE_MINUS_SRC_COLOR);
        GlStateManager.disableAlpha();
        client.getTextureManager().bindTexture(NOSE_CURSOR);
        Tessellator tessellator = Tessellator.getInstance();
        net.minecraft.client.renderer.BufferBuilder buffer = tessellator.getBuffer();
        buffer.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_TEX);
        buffer.pos(x - 4, y - 4, 0.0).tex(0.0, 0.0).endVertex();
        buffer.pos(x - 4, y + 5, 0.0).tex(0.0, 1.0).endVertex();
        buffer.pos(x + 5, y + 5, 0.0).tex(1.0, 1.0).endVertex();
        buffer.pos(x + 5, y - 4, 0.0).tex(1.0, 0.0).endVertex();
        tessellator.draw();
        GlStateManager.enableAlpha();
        GlStateManager.blendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
        GlStateManager.disableBlend();
        GlStateManager.color(1.0f, 1.0f, 1.0f, 1.0f);
    }
}
