package net.igobyjake.hobbycrossstitch.network;

import net.minecraft.network.FriendlyByteBuf;
//#if MC >= 1.20.2
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
//#endif
import net.minecraft.server.level.ServerPlayer;

/** A message from one of the screens to the server. Nothing is sent the other way: items and block entities reach clients by themselves. */
//#if MC >= 1.20.2
public interface ToServer extends CustomPacketPayload {
//#else
public interface ToServer {
//#endif
    /** Goes up when the messages change, so a client and server that don't match say so when joining. */
    String VERSION = "4";

    //#if MC < 1.20.2
    net.minecraft.resources.Identifier id();
    //#endif

    void write(FriendlyByteBuf buffer);

    /** Runs on the server's own thread. */
    void receive(ServerPlayer player);
}
