package immersive_aircraft.network.c2s;

import immersive_aircraft.cobalt.network.Message;
import immersive_aircraft.entity.VehicleEntity;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.network.PacketBuffer;
import net.minecraft.util.math.Vec3d;

/** 1.12.2 port of upstream network/c2s/CommandMessage.java. */
public class CommandMessage implements Message {
    private Key key;
    private double fx;
    private double fy;
    private double fz;

    public CommandMessage() {
    }

    public CommandMessage(Key key, Vec3d velocity) {
        this.key = key;
        this.fx = velocity.x;
        this.fy = velocity.y;
        this.fz = velocity.z;
    }

    @Override
    public void encode(PacketBuffer buf) {
        buf.writeInt(key.ordinal());
        buf.writeDouble(fx);
        buf.writeDouble(fy);
        buf.writeDouble(fz);
    }

    @Override
    public void decode(PacketBuffer buf) {
        int ordinal = buf.readInt();
        key = ordinal >= 0 && ordinal < Key.values().length ? Key.values()[ordinal] : Key.DISMOUNT;
        fx = buf.readDouble();
        fy = buf.readDouble();
        fz = buf.readDouble();
    }

    @Override
    public void receiveServer(EntityPlayerMP player) {
        if (player.getLowestRidingEntity() instanceof VehicleEntity) {
            VehicleEntity vehicle = (VehicleEntity) player.getLowestRidingEntity();
            if (key == Key.DISMOUNT) {
                boolean wasPilot = vehicle.getControllingPassenger() == player;
                Vec3d dismountLocation = vehicle.getDismountLocationForPassenger(player);
                player.dismountRidingEntity();
                if (dismountLocation != null) {
                    player.setPositionAndUpdate(dismountLocation.x, dismountLocation.y, dismountLocation.z);
                }
                player.setJumping(false);
                // Defensive: never leave the dismounted pilot server-side sneaking. A sneaking
                // right-click on the plane opens Vehicle Inventory instead of re-sitting.
                player.setSneaking(false);
                if (wasPilot) {
                    vehicle.chill();
                    vehicle.motionX = fx;
                    vehicle.motionY = fy;
                    vehicle.motionZ = fz;
                    vehicle.velocityChanged = true;
                }
            } else if (key == Key.BOOST) {
                if (vehicle.getControllingPassenger() == player && vehicle.canBoost()) {
                    vehicle.boost();
                }
            }
        }
    }

    public enum Key {
        DISMOUNT,
        BOOST,
        DAMAGE
    }
}
