package net.igobyjake.hobbycrossstitch.item;

import java.util.List;
import java.util.function.Consumer;
import net.igobyjake.hobbycrossstitch.PieceData;
import net.igobyjake.hobbycrossstitch.pattern.StitchPattern;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import org.jetbrains.annotations.Nullable;

/**
 * A finished cross stitch, in its frame: place it on the side or the top of a block, or use it in the air to
 * change how it is framed. With an empty hoop in the other hand it goes back on the hoop instead.
 */
public class FramedCrossStitchItem extends BlockItem {
    /** Set by the client half of the mod: opens the "how should this be framed" screen for the piece in that hand. */
    public static Consumer<InteractionHand> openDisplayScreen = hand -> {};

    public FramedCrossStitchItem(Block block, Item.Properties properties) {
        super(block, properties);
    }

    // Only reached when no block was clicked (clicking a block places the piece).
    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!PieceData.hasPattern(stack)) return InteractionResultHolder.pass(stack);
        ItemStack left = backOnHoop(level, player, hand, stack);
        // what is left goes in the hand here, and the old stack is handed back untouched:
        // in creative the game would otherwise give it its count back
        if (left != null) player.setItemInHand(hand, left);
        else if (level.isClientSide()) openDisplayScreen.accept(hand);
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide());
    }

    /** With an empty hoop in the other hand one piece goes on it: gives what is left in this hand, as a new stack, or null if there is no such hoop. */
    private static @Nullable ItemStack backOnHoop(Level level, Player player, InteractionHand hand, ItemStack stack) {
        InteractionHand other = HoopItem.otherHand(hand);
        ItemStack hoop = player.getItemInHand(other);
        if (!(hoop.getItem() instanceof HoopItem) || PieceData.hasPattern(hoop)) return null;
        ItemStack left = stack.copy();
        HoopItem.putBackOn(hoop, left);
        if (level.isClientSide()) HoopItem.openScreen.accept(other);
        return left;
    }

    public static ItemStack create(StitchPattern pattern) {
        ItemStack stack = new ItemStack(ModItems.FRAMED_CROSS_STITCH.get());
        PieceData.setPattern(stack, pattern);
        return stack;
    }

    /** A piece is called what its pattern is called (a name from an anvil still comes first). */
    @Override
    public Component getName(ItemStack stack) {
        return PatternTooltip.name(stack, super.getName(stack));
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> lines, TooltipFlag flag) {
        addLines(stack, lines::add);
    }

    private static void addLines(ItemStack stack, Consumer<Component> lines) {
        PatternTooltip.add(stack, lines);
        if (PieceData.hasPattern(stack)) lines.accept(Component.translatable("tooltip.hobbycrossstitch.back_on_hoop").withStyle(ChatFormatting.DARK_GRAY));
    }

}
