package immersive_aircraft.network;

import immersive_aircraft.cobalt.network.Message;
import immersive_aircraft.cobalt.network.NetworkHandler;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import net.minecraft.network.PacketBuffer;
import net.minecraftforge.fml.common.network.simpleimpl.IMessage;
import net.minecraftforge.fml.common.network.simpleimpl.IMessageHandler;
import net.minecraftforge.fml.common.network.simpleimpl.MessageContext;

/**
 * The single 1.12.2 channel packet: an int message id followed by payload bytes.
 * onMessage runs on the network thread; NetworkHandler.dispatch schedules the
 * actual Message handling on the client or server main thread.
 */
public class MainNetworkMessage implements IMessage, IMessageHandler<MainNetworkMessage, IMessage> {
    private int id;
    private byte[] payload = new byte[0];

    public MainNetworkMessage() {
    }

    public MainNetworkMessage(int id, byte[] payload) {
        this.id = id;
        this.payload = payload == null ? new byte[0] : payload;
    }

    public MainNetworkMessage(Message message) {
        MainNetworkMessage wrapped = NetworkHandler.wrap(message);
        this.id = wrapped.id;
        this.payload = wrapped.payload;
    }

    public int getId() {
        return id;
    }

    public byte[] getPayload() {
        return payload;
    }

    @Override
    public void fromBytes(ByteBuf buf) {
        PacketBuffer packet = new PacketBuffer(buf);
        id = packet.readVarInt();
        int length = packet.readVarInt();
        payload = new byte[length];
        packet.readBytes(payload);
    }

    @Override
    public void toBytes(ByteBuf buf) {
        PacketBuffer packet = new PacketBuffer(buf);
        packet.writeVarInt(id);
        packet.writeVarInt(payload.length);
        packet.writeBytes(payload);
    }

    @Override
    public IMessage onMessage(MainNetworkMessage message, MessageContext ctx) {
        Class<? extends Message> clazz = NetworkHandler.getMessageClass(message.id);
        if (clazz == null) {
            org.apache.logging.log4j.LogManager.getLogger().warn("[immersive_aircraft] Unknown message id: " + message.id);
            return null;
        }
        try {
            Message decoded = clazz.newInstance();
            io.netty.buffer.ByteBuf buffer = Unpooled.wrappedBuffer(message.payload);
            try {
                decoded.decode(new PacketBuffer(buffer));
            } finally {
                buffer.release();
            }
            NetworkHandler.dispatch(decoded, ctx);
        } catch (Exception e) {
            org.apache.logging.log4j.LogManager.getLogger().error("[immersive_aircraft] Failed to handle message id " + message.id, e);
        }
        return null;
    }
}
