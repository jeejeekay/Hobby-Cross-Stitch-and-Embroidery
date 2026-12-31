package net.igobyjake.hobbycrossstitch.item;

import java.util.List;
import net.igobyjake.hobbycrossstitch.PieceData;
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

/** A framed cross stitch: place it on the side or the top of a block, or use it in the air to change how it is framed. */
public class FramedCrossStitchItem extends BlockItem {
    public FramedCrossStitchItem(Block block, Item.Properties properties) {
        super(block, properties);
    }

    // Only reached when no block was clicked (clicking a block places the piece).
    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!PieceData.hasPattern(stack)) return InteractionResultHolder.pass(stack);
        if (level.isClientSide) {
            CrossStitchItem.openDisplayScreen.accept(hand);
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    /** A piece is called what its pattern is called (a name from an anvil still comes first). */
    @Override
    public Component getName(ItemStack stack) {
        return PatternTooltip.name(stack, super.getName(stack));
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> lines, TooltipFlag flag) {
        PatternTooltip.add(stack, lines::add);
    }
}
