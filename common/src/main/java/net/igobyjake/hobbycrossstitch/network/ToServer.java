package net.igobyjake.hobbycrossstitch.network;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;

/** A message from one of the screens to the server. Nothing is sent the other way: items and block entities reach clients by themselves. */
public interface ToServer extends CustomPacketPayload {
    /** Goes up when the messages change, so a client and server that don't match say so when joining. */
    String VERSION = "5";

    void write(FriendlyByteBuf buffer);

    /** Runs on the server's own thread. */
    void receive(ServerPlayer player);
}
