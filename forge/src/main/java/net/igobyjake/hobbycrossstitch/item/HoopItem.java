package net.igobyjake.hobbycrossstitch.item;

import java.util.List;
import java.util.function.Consumer;
import net.igobyjake.hobbycrossstitch.PieceData;
import net.igobyjake.hobbycrossstitch.pattern.StitchPattern;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

/**
 * An embroidery hoop. Using it opens the stitching screen. An empty hoop first takes one paper from
 * the player as its cloth; the work in progress is then kept on the hoop (in its NBT)
 * until it is taken off as a finished cross stitch. With a finished cross stitch in the other hand, an
 * empty hoop takes that instead, so a piece can always be worked on again.
 */
public class HoopItem extends Item {
    /** Set by the client half of the mod: opens the stitching screen for the hoop in that hand. */
    public static Consumer<InteractionHand> openScreen = hand -> {};

    public HoopItem(Item.Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!PieceData.hasPattern(stack) && !putBackOn(player, stack, otherHand(hand))) {
            boolean free = player.getAbilities().instabuild;
            int paperSlot = free ? -1 : findPaper(player.getInventory());
            if (!free && paperSlot < 0) {
                if (level.isClientSide) player.displayClientMessage(Component.translatable("message.hobbycrossstitch.need_paper"), true);
                return InteractionResultHolder.fail(stack);
            }
            if (!level.isClientSide) {
                if (!free) player.getInventory().removeItem(paperSlot, 1);
                PieceData.setPattern(stack, StitchPattern.EMPTY);
            }
        }
        if (level.isClientSide) openScreen.accept(hand);
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    private static InteractionHand otherHand(InteractionHand hand) {
        return hand == InteractionHand.MAIN_HAND ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND;
    }

    /**
     * Puts one finished piece from that hand back on the empty hoop, stitches, name and shape. How it was
     * going to be framed is not kept: that is chosen again once it comes off. False when there is no piece there.
     */
    private static boolean putBackOn(Player player, ItemStack hoop, InteractionHand hand) {
        ItemStack piece = player.getItemInHand(hand);
        if (!(piece.getItem() instanceof CrossStitchItem) || !PieceData.hasPattern(piece)) return false;
        // on both sides: the screen opens at once and has to show these stitches, not a bare cloth
        PieceData.setPattern(hoop, PieceData.pattern(piece));
        PieceData.setRound(hoop, PieceData.isRound(piece));
        piece.shrink(1);
        return true;
    }

    private static int findPaper(Inventory inventory) {
        for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
            if (inventory.getItem(slot).is(Items.PAPER)) return slot;
        }
        return -1;
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> lines, TooltipFlag flag) {
        PatternTooltip.add(stack, lines::add);
    }
}
