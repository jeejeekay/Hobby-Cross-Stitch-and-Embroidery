package net.igobyjake.hobbycrossstitch.network;

import java.io.ByteArrayOutputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.Supplier;
import net.igobyjake.hobbycrossstitch.PieceData;
import net.igobyjake.hobbycrossstitch.item.FramedCrossStitchItem;
import net.igobyjake.hobbycrossstitch.item.HoopItem;
import net.igobyjake.hobbycrossstitch.pattern.StitchPattern;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.network.NetworkEvent;

/**
 * Sent by the stitching screen: "this is what the cloth on the hoop in my hand looks like now".
 * With {@code takeOff} the cloth also comes off the hoop as a finished cross stitch.
 *
 * <p>This version of Minecraft refuses a packet of more than 32 KB from a player, and a big, busy
 * cloth can be more than twice that, so the pattern is sent in parts that the server puts back together.
 */
record SaveHoopMessage(boolean mainHand, boolean round, boolean takeOff, int part, int parts, byte[] bytes) {
    /** The most pattern bytes in one packet; the rest of the 32767 is for the few numbers beside it. */
    static final int PART_SIZE = 30000;
    private static final int MAX_PARTS = (StitchPattern.MAX_PACKED + PART_SIZE - 1) / PART_SIZE;

    /** The parts that have arrived from each player. Only touched on the server's own thread. */
    private static final Map<ServerPlayer, Received> RECEIVED = new WeakHashMap<>();

    private static final class Received {
        private int next;
        private final ByteArrayOutputStream bytes = new ByteArrayOutputStream();
    }

    static List<SaveHoopMessage> split(boolean mainHand, StitchPattern pattern, boolean round, boolean takeOff) {
        byte[] all = pattern.bytes();
        int parts = Math.max(1, (all.length + PART_SIZE - 1) / PART_SIZE);
        List<SaveHoopMessage> messages = new ArrayList<>();
        for (int i = 0; i < parts; i++) {
            messages.add(new SaveHoopMessage(mainHand, round, takeOff, i, parts, Arrays.copyOfRange(all, i * PART_SIZE, Math.min(all.length, (i + 1) * PART_SIZE))));
        }
        return messages;
    }

    SaveHoopMessage(FriendlyByteBuf buffer) {
        this(buffer.readBoolean(), buffer.readBoolean(), buffer.readBoolean(), buffer.readVarInt(), buffer.readVarInt(), buffer.readByteArray(PART_SIZE));
    }

    void write(FriendlyByteBuf buffer) {
        buffer.writeBoolean(mainHand);
        buffer.writeBoolean(round);
        buffer.writeBoolean(takeOff);
        buffer.writeVarInt(part);
        buffer.writeVarInt(parts);
        buffer.writeByteArray(bytes);
    }

    void handle(Supplier<NetworkEvent.Context> context) {
        context.get().enqueueWork(() -> {
            ServerPlayer player = context.get().getSender();
            if (player != null) receive(player);
        });
        context.get().setPacketHandled(true);
    }

    /** Runs on the server. Parts always arrive in order, so anything else is nonsense and is dropped. */
    void receive(ServerPlayer player) {
        if (parts < 1 || parts > MAX_PARTS || part < 0 || part >= parts) return;
        if (part == 0) RECEIVED.put(player, new Received());
        Received received = RECEIVED.get(player);
        if (received == null || received.next != part) {
            RECEIVED.remove(player);
            return;
        }
        received.bytes.writeBytes(bytes);
        received.next++;
        if (received.next < parts) return;
        RECEIVED.remove(player);
        apply(player, mainHand, StitchPattern.fromBytes(received.bytes.toByteArray()), round, takeOff);
    }

    private static void apply(Player player, boolean mainHand, StitchPattern pattern, boolean round, boolean takeOff) {
        ItemStack hoop = player.getItemInHand(mainHand ? InteractionHand.MAIN_HAND : InteractionHand.OFF_HAND);
        // Only a hoop that already has its cloth can be stitched on (the paper was paid when it was first used).
        if (!(hoop.getItem() instanceof HoopItem) || !PieceData.hasPattern(hoop)) return;

        PieceData.setRound(hoop, round);
        if (!takeOff) {
            PieceData.setPattern(hoop, pattern);
            return;
        }
        PieceData.setPattern(hoop, null);
        // A cloth nobody stitched on is still just paper. A finished piece starts out the shape of its hoop.
        ItemStack result = pattern.isBlank() ? new ItemStack(Items.PAPER) : FramedCrossStitchItem.create(pattern);
        if (!pattern.isBlank()) PieceData.setRound(result, round);
        if (!player.addItem(result)) player.drop(result, false);
    }
}
