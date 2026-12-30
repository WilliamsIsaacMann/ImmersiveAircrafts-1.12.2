package immersive_aircraft.client.render.entity.renderer;

import immersive_aircraft.entity.PassengerPosture;
import immersive_aircraft.entity.VehicleEntity;
import immersive_aircraft.entity.misc.PassengerPositionDescriptor;
import net.minecraft.client.entity.AbstractClientPlayer;
import net.minecraft.client.model.ModelPlayer;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.client.renderer.entity.RenderPlayer;
import net.minecraft.entity.Entity;

/**
 * 1.12.2 RenderPlayer subclass that reproduces the upstream posture/tilt
 * behaviour (HumanoidModelMixin, PlayerEntityRendererMixin,
 * LivingEntityRendererMixin, ClientPlayerEntityMixin) without mixins.
 */
public class IAPlayerRenderer extends RenderPlayer {
    public IAPlayerRenderer(RenderManager renderManager, boolean smallArms) {
        super(renderManager, smallArms);
    }

    private static VehicleEntity vehicleOf(AbstractClientPlayer player) {
        Entity riding = player.getRidingEntity();
        return riding instanceof VehicleEntity ? (VehicleEntity) riding : null;
    }

    @Override
    protected void renderLivingAt(AbstractClientPlayer player, double x, double y, double z) {
        VehicleEntity vehicle = vehicleOf(player);
        if (vehicle != null) {
            // Cancel vanilla RenderPlayer's -0.125 offset while sneaking (Shift is throttle down).
            if (player.isSneaking()) {
                y += 0.125;
            }
            PassengerPositionDescriptor position = vehicle.getPassengerPosition(player);
            if (position != null && position.posture() == PassengerPosture.CROUCHING) {
                y -= 0.125;
            }
        }
        super.renderLivingAt(player, x, y, z);
    }

    @Override
    protected void applyRotations(AbstractClientPlayer player, float ageInTicks, float rotationYaw, float partialTicks) {
        super.applyRotations(player, ageInTicks, rotationYaw, partialTicks);

        VehicleEntity vehicle = vehicleOf(player);
        if (vehicle == null) {
            return;
        }
        PassengerPositionDescriptor position = vehicle.getPassengerPosition(player);
        PassengerPosture posture = position == null ? PassengerPosture.SEATED : position.posture();

        // Seated pose flags: set before setRotationAngles (called by ModelPlayer.render).
        ModelPlayer model = getMainModel();
        model.isRiding = posture == PassengerPosture.SEATED;
        model.isSneak = posture == PassengerPosture.CROUCHING;

        // Tilt with the vehicle (upstream LivingEntityRendererMixin).
        float relativeYaw = rotationYaw - vehicle.getViewYRot(partialTicks);
        GlStateManager.rotate(relativeYaw, 0.0f, 1.0f, 0.0f);
        GlStateManager.rotate(-vehicle.getViewXRot(partialTicks), 1.0f, 0.0f, 0.0f);
        GlStateManager.rotate(-vehicle.getRoll(partialTicks), 0.0f, 0.0f, 1.0f);
        GlStateManager.rotate(-relativeYaw, 0.0f, 1.0f, 0.0f);

        if (position != null) {
            float pivot = posture == PassengerPosture.SEATED ? 0.6f : 0.0f;
            GlStateManager.translate(0.0f, pivot, 0.0f);
            GlStateManager.rotate((float) Math.toDegrees(-position.pitch()), 1.0f, 0.0f, 0.0f);
            GlStateManager.rotate((float) Math.toDegrees(-position.roll()), 0.0f, 0.0f, 1.0f);
            GlStateManager.translate(0.0f, -pivot, 0.0f);
        }
    }
}
