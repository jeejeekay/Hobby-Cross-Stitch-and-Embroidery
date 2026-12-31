package net.igobyjake.hobbycrossstitch.item;

import java.util.function.Consumer;
import net.igobyjake.hobbycrossstitch.ModComponents;
import net.igobyjake.hobbycrossstitch.pattern.StitchPattern;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;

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
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!stack.has(ModComponents.PATTERN.get())) return InteractionResult.PASS;
        InteractionHand other = HoopItem.otherHand(hand);
        ItemStack hoop = player.getItemInHand(other);
        if (hoop.getItem() instanceof HoopItem && !hoop.has(ModComponents.PATTERN.get())) {
            // a new stack for what is left: in creative the game could give the old one its count back
            ItemStack left = stack.copy();
            HoopItem.putBackOn(hoop, left);
            if (level.isClientSide()) HoopItem.openScreen.accept(other);
            return InteractionResult.SUCCESS.heldItemTransformedTo(left);
        }
        if (level.isClientSide()) {
            openDisplayScreen.accept(hand);
        }
        return InteractionResult.SUCCESS;
    }

    public static ItemStack create(StitchPattern pattern) {
        ItemStack stack = new ItemStack(ModItems.FRAMED_CROSS_STITCH.get());
        stack.set(ModComponents.PATTERN.get(), pattern);
        if (!pattern.title().isEmpty()) stack.set(DataComponents.ITEM_NAME, Component.literal(pattern.title()));
        return stack;
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, TooltipDisplay display, Consumer<Component> lines, TooltipFlag flag) {
        PatternTooltip.add(stack, lines);
        if (stack.has(ModComponents.PATTERN.get())) lines.accept(Component.translatable("tooltip.hobbycrossstitch.back_on_hoop").withStyle(ChatFormatting.DARK_GRAY));
    }
}
