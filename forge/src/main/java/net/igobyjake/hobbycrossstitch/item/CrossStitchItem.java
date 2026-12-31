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
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

/** A finished piece taken off the hoop: paper with a pattern on it, ready to be copied or framed. */
public class CrossStitchItem extends Item {
    /** Set by the client half of the mod: opens the "how should this be framed" screen for the piece in that hand. */
    public static Consumer<InteractionHand> openDisplayScreen = hand -> {};

    public CrossStitchItem(Item.Properties properties) {
        super(properties);
    }

    // Used in the air: choose the stitch size and where the frame sits.
    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!PieceData.hasPattern(stack)) return InteractionResultHolder.pass(stack);
        if (level.isClientSide) openDisplayScreen.accept(hand);
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    public static ItemStack create(StitchPattern pattern) {
        ItemStack stack = new ItemStack(ModItems.CROSS_STITCH.get());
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
        PatternTooltip.add(stack, lines::add);
        if (PieceData.hasPattern(stack)) lines.add(Component.translatable("tooltip.hobbycrossstitch.back_on_hoop").withStyle(ChatFormatting.DARK_GRAY));
    }
}
