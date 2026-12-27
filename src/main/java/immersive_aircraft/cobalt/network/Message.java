package immersive_aircraft.cobalt.network;

import net.minecraft.network.PacketBuffer;

/**
 * 1.12.2 port of upstream immersive_aircraft.cobalt.network.Message.
 * Every implementation must have a public no-arg constructor so that
 * NetworkHandler can instantiate it on the receiving side before decode().
 */
public interface Message {
    void encode(PacketBuffer buf);

    void decode(PacketBuffer buf);

    default void receiveClient() {
    }

    default void receiveServer(net.minecraft.entity.player.EntityPlayerMP player) {
    }
}
