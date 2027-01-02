package net.igobyjake.hobbycrossstitch.network;

import net.igobyjake.hobbycrossstitch.HobbyCrossStitch;
import net.igobyjake.hobbycrossstitch.PieceData;
import net.igobyjake.hobbycrossstitch.item.FramedCrossStitchItem;
import net.igobyjake.hobbycrossstitch.pattern.DisplaySettings;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;

/** Sent by the framing screen: how the finished or framed piece in the player's hand should be framed. */
public record SetDisplayMessage(boolean mainHand, DisplaySettings display, boolean round) implements ToServer {
    public static final ResourceLocation ID = HobbyCrossStitch.id("set_display");

    @Override
    public ResourceLocation id() {
        return ID;
    }

    public SetDisplayMessage(FriendlyByteBuf buffer) {
        this(buffer.readBoolean(), new DisplaySettings(buffer.readVarInt(), buffer.readVarInt(), buffer.readVarInt(), buffer.readVarInt(), buffer.readVarInt()), buffer.readBoolean());
    }

    @Override
    public void write(FriendlyByteBuf buffer) {
        buffer.writeBoolean(mainHand);
        buffer.writeVarInt(display.scale());
        buffer.writeVarInt(display.left());
        buffer.writeVarInt(display.top());
        buffer.writeVarInt(display.right());
        buffer.writeVarInt(display.bottom());
        buffer.writeBoolean(round);
    }

    @Override
    public void receive(ServerPlayer player) {
        ItemStack stack = player.getItemInHand(mainHand ? InteractionHand.MAIN_HAND : InteractionHand.OFF_HAND);
        boolean finishedPiece = stack.getItem() instanceof FramedCrossStitchItem;
        if (!finishedPiece || !PieceData.hasPattern(stack)) return;
        PieceData.setRound(stack, round);
        PieceData.setDisplay(stack, display);   // the defaults are stored as nothing, so untouched and reset pieces still stack together
    }
}
