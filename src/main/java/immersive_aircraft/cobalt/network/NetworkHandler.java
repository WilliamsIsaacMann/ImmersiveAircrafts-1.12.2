package immersive_aircraft.cobalt.network;

import immersive_aircraft.network.MainNetworkMessage;
import immersive_aircraft.network.MessageHandler;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.network.PacketBuffer;
import net.minecraftforge.fml.common.FMLCommonHandler;
import net.minecraftforge.fml.common.network.NetworkRegistry;
import net.minecraftforge.fml.common.network.simpleimpl.IMessage;
import net.minecraftforge.fml.common.network.simpleimpl.IMessageHandler;
import net.minecraftforge.fml.common.network.simpleimpl.MessageContext;
import net.minecraftforge.fml.common.network.simpleimpl.SimpleNetworkWrapper;
import net.minecraftforge.fml.relauncher.Side;

import java.util.HashMap;
import java.util.Map;

/**
 * 1.12.2 equivalents of upstream cobalt/network/NetworkHandler.java and the
 * per-message CustomPacketPayload registrations: a single SimpleNetworkWrapper
 * channel carrying an int message id plus payload bytes, dispatched to the
 * registered {@link Message} implementations on the main client/server thread.
 */
public final class NetworkHandler {
    public static final String CHANNEL_NAME = "immersive_aircraft";
    public static final int MAIN_PACKET_ID = 0;

    public static SimpleNetworkWrapper CHANNEL;

    private static final Map<Integer, Class<? extends Message>> ID_TO_MESSAGE = new HashMap<>();
    private static final Map<Class<? extends Message>, Integer> MESSAGE_TO_ID = new HashMap<>();
    private static boolean initialized;

    private NetworkHandler() {
    }

    /** Idempotent: safe to call from either common or client initialization. */
    public static void init() {
        if (initialized) {
            return;
        }
        initialized = true;
        CHANNEL = NetworkRegistry.INSTANCE.newSimpleChannel(CHANNEL_NAME);
        CHANNEL.registerMessage(MainNetworkMessage.class, MainNetworkMessage.class, MAIN_PACKET_ID, Side.CLIENT);
        CHANNEL.registerMessage(MainNetworkMessage.class, MainNetworkMessage.class, MAIN_PACKET_ID, Side.SERVER);
        MessageHandler.registerMessages();
    }

    public static void register(int id, Class<? extends Message> messageClass) {
        if (ID_TO_MESSAGE.containsKey(id) && ID_TO_MESSAGE.get(id) != messageClass) {
            throw new IllegalArgumentException("Duplicate packet id " + id + " for " + messageClass.getName());
        }
        ID_TO_MESSAGE.put(id, messageClass);
        MESSAGE_TO_ID.put(messageClass, id);
    }

    public static int getId(Class<? extends Message> messageClass) {
        Integer id = MESSAGE_TO_ID.get(messageClass);
        if (id == null) {
            throw new IllegalStateException("Unregistered message: " + messageClass.getName());
        }
        return id;
    }

    public static Class<? extends Message> getMessageClass(int id) {
        return ID_TO_MESSAGE.get(id);
    }

    public static MainNetworkMessage wrap(Message message) {
        init();
        int id = getId(message.getClass());
        ByteBuf buffer = Unpooled.buffer();
        try {
            message.encode(new PacketBuffer(buffer));
            byte[] payload = new byte[buffer.readableBytes()];
            buffer.readBytes(payload);
            return new MainNetworkMessage(id, payload);
        } finally {
            buffer.release();
        }
    }

    public static void sendToServer(Message message) {
        init();
        CHANNEL.sendToServer(wrap(message));
    }

    public static void sendToPlayer(Message message, EntityPlayerMP player) {
        init();
        CHANNEL.sendTo(wrap(message), player);
    }

    public static void sendToAll(Message message) {
        init();
        CHANNEL.sendToAll(wrap(message));
    }

    public static void sendToDimension(Message message, int dimension) {
        init();
        CHANNEL.sendToDimension(wrap(message), dimension);
    }

    public static void sendToTrackingPlayers(Message message, Entity origin) {
        init();
        CHANNEL.sendToAllTracking(wrap(message), origin);
    }

    /** Main-thread dispatch for a decoded message. */
    public static void dispatch(Message message, MessageContext context) {
        if (context.side == Side.CLIENT) {
            if (FMLCommonHandler.instance().getEffectiveSide().isClient()) {
                net.minecraft.client.Minecraft.getMinecraft().addScheduledTask(
                        () -> immersive_aircraft.network.ClientMessageHandler.dispatch(message));
            }
        } else {
            EntityPlayerMP player = context.getServerHandler() == null ? null : context.getServerHandler().player;
            if (player != null) {
                FMLCommonHandler.instance().getMinecraftServerInstance().addScheduledTask(
                        () -> message.receiveServer(player));
            }
        }
    }
}
