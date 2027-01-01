package net.igobyjake.hobbycrossstitch.network;

import java.io.ByteArrayOutputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.igobyjake.hobbycrossstitch.HobbyCrossStitch;
//#if MC >= 1.20.5
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
//#else
import net.minecraft.resources.Identifier;
//#endif
import net.igobyjake.hobbycrossstitch.PieceData;
import net.igobyjake.hobbycrossstitch.item.FramedCrossStitchItem;
import net.igobyjake.hobbycrossstitch.item.HoopItem;
import net.igobyjake.hobbycrossstitch.pattern.StitchPattern;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
//#if MC >= 26.3
import net.minecraft.util.Prediction;
//#endif
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * Sent by the stitching screen: "this is what the cloth on the hoop in my hand looks like now".
 * With {@code takeOff} the cloth also comes off the hoop as a finished cross stitch.
 *
 * <p>Minecraft refuses a packet of more than 32 KB from a player, and a big, busy
 * cloth can be more than twice that, so the pattern is sent in parts that the server puts back together.
 */
public record SaveHoopMessage(boolean mainHand, boolean round, boolean takeOff, int part, int parts, byte[] bytes) implements ToServer {
    //#if MC >= 1.20.5
    public static final CustomPacketPayload.Type<SaveHoopMessage> TYPE = new CustomPacketPayload.Type<>(HobbyCrossStitch.id("save_hoop"));
    public static final StreamCodec<FriendlyByteBuf, SaveHoopMessage> CODEC = CustomPacketPayload.codec(SaveHoopMessage::write, SaveHoopMessage::new);

    @Override
    public CustomPacketPayload.Type<SaveHoopMessage> type() {
        return TYPE;
    }
    //#else
    public static final Identifier ID = HobbyCrossStitch.id("save_hoop");

    @Override
    public Identifier id() {
        return ID;
    }
    //#endif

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

    public SaveHoopMessage(FriendlyByteBuf buffer) {
        this(buffer.readBoolean(), buffer.readBoolean(), buffer.readBoolean(), buffer.readVarInt(), buffer.readVarInt(), buffer.readByteArray(PART_SIZE));
    }

    @Override
    public void write(FriendlyByteBuf buffer) {
        buffer.writeBoolean(mainHand);
        buffer.writeBoolean(round);
        buffer.writeBoolean(takeOff);
        buffer.writeVarInt(part);
        buffer.writeVarInt(parts);
        buffer.writeByteArray(bytes);
    }

    /** Parts always arrive in order, so anything else is nonsense and is dropped. */
    @Override
    public void receive(ServerPlayer player) {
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
        if (!player.addItem(result)) drop(player, result);
    }

    private static void drop(Player player, ItemStack stack) {
        //#if MC >= 26.3
        player.drop(stack, false, Prediction.SERVER_ONLY);
        //#else
        player.drop(stack, false);
        //#endif
    }
}
