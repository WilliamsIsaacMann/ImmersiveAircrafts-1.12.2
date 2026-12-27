package immersive_aircraft.network.c2s;

import immersive_aircraft.cobalt.network.Message;
import immersive_aircraft.config.Config;
import immersive_aircraft.entity.VehicleEntity;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.network.PacketBuffer;
import net.minecraft.util.DamageSource;

/** 1.12.2 port of upstream network/c2s/CollisionMessage.java. */
public class CollisionMessage implements Message {
    private float damage;

    public CollisionMessage() {
    }

    public CollisionMessage(float damage) {
        this.damage = damage;
    }

    @Override
    public void encode(PacketBuffer buf) {
        buf.writeFloat(damage);
    }

    @Override
    public void decode(PacketBuffer buf) {
        damage = buf.readFloat();
    }

    @Override
    public void receiveServer(EntityPlayerMP player) {
        Config config = Config.getInstance();
        if (player.getLowestRidingEntity() instanceof VehicleEntity
                && ((VehicleEntity) player.getLowestRidingEntity()).getControllingPassenger() == player
                && config.collisionDamage) {
            VehicleEntity vehicle = (VehicleEntity) player.getLowestRidingEntity();
            float appliedDamage = damage * config.collisionDamageMultiplier;
            vehicle.attackEntityFrom(DamageSource.FALL, appliedDamage);
            if (vehicle.isDead) {
                float crashDamage = appliedDamage * config.crashDamage;
                if (config.preventKillThroughCrash) {
                    crashDamage = Math.min(crashDamage, player.getHealth() - 1.0f);
                }
                player.attackEntityFrom(DamageSource.FALL, crashDamage);
            }
        }
    }
}
