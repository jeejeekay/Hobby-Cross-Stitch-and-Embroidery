package net.igobyjake.hobbycrossstitch.network;

import java.util.function.Supplier;
import net.igobyjake.hobbycrossstitch.PieceData;
import net.igobyjake.hobbycrossstitch.item.CrossStitchItem;
import net.igobyjake.hobbycrossstitch.item.FramedCrossStitchItem;
import net.igobyjake.hobbycrossstitch.pattern.DisplaySettings;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.network.NetworkEvent;

/** Sent by the framing screen: how the finished or framed piece in the player's hand should be framed. */
record SetDisplayMessage(boolean mainHand, DisplaySettings display, boolean round) {
    SetDisplayMessage(FriendlyByteBuf buffer) {
        this(buffer.readBoolean(), new DisplaySettings(buffer.readVarInt(), buffer.readVarInt(), buffer.readVarInt(), buffer.readVarInt()), buffer.readBoolean());
    }

    void write(FriendlyByteBuf buffer) {
        buffer.writeBoolean(mainHand);
        buffer.writeVarInt(display.scale());
        buffer.writeVarInt(display.margin());
        buffer.writeVarInt(display.dx());
        buffer.writeVarInt(display.dy());
        buffer.writeBoolean(round);
    }

    void handle(Supplier<NetworkEvent.Context> context) {
        context.get().enqueueWork(() -> {
            Player player = context.get().getSender();
            if (player != null) apply(player);
        });
        context.get().setPacketHandled(true);
    }

    /** Runs on the server. */
    void apply(Player player) {
        ItemStack stack = player.getItemInHand(mainHand ? InteractionHand.MAIN_HAND : InteractionHand.OFF_HAND);
        boolean finishedPiece = stack.getItem() instanceof CrossStitchItem || stack.getItem() instanceof FramedCrossStitchItem;
        if (!finishedPiece || !PieceData.hasPattern(stack)) return;
        PieceData.setRound(stack, round);
        PieceData.setDisplay(stack, display);   // the defaults are stored as nothing, so untouched and reset pieces still stack together
    }
}
