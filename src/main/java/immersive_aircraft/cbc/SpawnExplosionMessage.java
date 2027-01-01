package immersive_aircraft.cbc;

import io.netty.buffer.ByteBuf;
import net.minecraftforge.fml.common.FMLCommonHandler;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import net.minecraftforge.fml.common.network.simpleimpl.IMessage;
import net.minecraftforge.fml.common.network.simpleimpl.IMessageHandler;
import net.minecraftforge.fml.common.network.simpleimpl.MessageContext;

/**
 * Tells the client to render the explosion at a given position.
 *
 * <p>The packet carries the explosion {@code power} (particle sizing scale)
 * and the receiving player's knockback vector, which the client applies
 * directly to its own player entity (player motion is client-authoritative).</p>
 */
public class SpawnExplosionMessage implements IMessage {

    private double x, y, z;
    private float power;
    private boolean isPlume;
    private float knockbackX, knockbackY, knockbackZ;

    public SpawnExplosionMessage() {
    }

    public SpawnExplosionMessage(double x, double y, double z, float power, boolean isPlume,
                                 float knockbackX, float knockbackY, float knockbackZ) {
        this.x = x;
        this.y = y;
        this.z = z;
        this.power = power;
        this.isPlume = isPlume;
        this.knockbackX = knockbackX;
        this.knockbackY = knockbackY;
        this.knockbackZ = knockbackZ;
    }

    public double getX() { return this.x; }
    public double getY() { return this.y; }
    public double getZ() { return this.z; }
    public float getPower() { return this.power; }
    public boolean isPlume() { return this.isPlume; }
    public float getKnockbackX() { return this.knockbackX; }
    public float getKnockbackY() { return this.knockbackY; }
    public float getKnockbackZ() { return this.knockbackZ; }

    @Override
    public void fromBytes(ByteBuf buf) {
        this.x = buf.readDouble();
        this.y = buf.readDouble();
        this.z = buf.readDouble();
        this.power = buf.readFloat();
        this.isPlume = buf.readBoolean();
        this.knockbackX = buf.readFloat();
        this.knockbackY = buf.readFloat();
        this.knockbackZ = buf.readFloat();
    }

    @Override
    public void toBytes(ByteBuf buf) {
        buf.writeDouble(this.x);
        buf.writeDouble(this.y);
        buf.writeDouble(this.z);
        buf.writeFloat(this.power);
        buf.writeBoolean(this.isPlume);
        buf.writeFloat(this.knockbackX);
        buf.writeFloat(this.knockbackY);
        buf.writeFloat(this.knockbackZ);
    }

    public static class Handler implements IMessageHandler<SpawnExplosionMessage, IMessage> {
        @Override
        public IMessage onMessage(final SpawnExplosionMessage message, MessageContext ctx) {
            // Dedicated servers never run the client-only dispatch method.
            if (FMLCommonHandler.instance().getEffectiveSide().isClient()) {
                dispatchClient(message);
            }
            return null;
        }

        @SideOnly(Side.CLIENT)
        private static void dispatchClient(final SpawnExplosionMessage message) {
            // Reflection-only dispatch keeps client-only visual classes out of common bytecode.
            net.minecraft.client.Minecraft.getMinecraft().addScheduledTask(() -> {
                try {
                    Class.forName("immersive_aircraft.cbc.CbcExplosionClient")
                        .getMethod("onSpawnExplosionMessage", SpawnExplosionMessage.class)
                        .invoke(null, message);
                } catch (Throwable t) {
                    CbcExplosion.LOGGER.error("[immersive_aircraft] CBC explosion client dispatch failed", t);
                }
            });
        }
    }
}
