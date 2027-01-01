package net.igobyjake.hobbycrossstitch.item;

//#if MC < 1.21.5
import java.util.List;
//#endif
import java.util.function.Consumer;
import net.igobyjake.hobbycrossstitch.PieceData;
import net.igobyjake.hobbycrossstitch.pattern.StitchPattern;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
//#if MC < 1.21.2
import net.minecraft.world.InteractionResultHolder;
//#endif
//#if MC >= 1.20.5 and MC < 1.21.5
import net.minecraft.world.entity.Entity;
//#endif
//#if MC >= 1.21.5
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.component.TooltipDisplay;
//#endif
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
 * the player as its cloth; the work in progress is then kept on the hoop (see {@link PieceData})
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
    //#if MC >= 1.21.2
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        return open(level, player, hand);
    }
    //#else
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        return open(level, player, hand) == InteractionResult.FAIL ? InteractionResultHolder.fail(stack) : InteractionResultHolder.sidedSuccess(stack, level.isClientSide());
    }
    //#endif

    private static InteractionResult open(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!PieceData.hasPattern(stack) && !putBackOn(stack, player.getItemInHand(otherHand(hand)))) {
            //#if MC >= 1.20.5
            boolean free = player.hasInfiniteMaterials();
            //#else
            boolean free = player.getAbilities().instabuild;
            //#endif
            int paperSlot = free ? -1 : findPaper(player.getInventory());
            if (!free && paperSlot < 0) {
                //#if MC >= 26.1
                if (level.isClientSide()) player.sendOverlayMessage(Component.translatable("message.hobbycrossstitch.need_paper"));
                //#else
                if (level.isClientSide()) player.displayClientMessage(Component.translatable("message.hobbycrossstitch.need_paper"), true);
                //#endif
                return InteractionResult.FAIL;
            }
            if (!level.isClientSide()) {
                if (!free) player.getInventory().removeItem(paperSlot, 1);
                PieceData.setPattern(stack, StitchPattern.EMPTY);
            }
        }
        if (level.isClientSide()) openScreen.accept(hand);
        return InteractionResult.SUCCESS;
    }

    static InteractionHand otherHand(InteractionHand hand) {
        return hand == InteractionHand.MAIN_HAND ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND;
    }

    /**
     * Puts one finished piece back on the empty hoop, stitches, name and shape. How it was
     * going to be framed is not kept: that is chosen again once it comes off. False when that is not a finished piece.
     */
    static boolean putBackOn(ItemStack hoop, ItemStack piece) {
        if (!(piece.getItem() instanceof FramedCrossStitchItem) || !PieceData.hasPattern(piece)) return false;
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
    //#if MC >= 1.21.5
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, TooltipDisplay display, Consumer<Component> lines, TooltipFlag flag) {
        addLines(stack, lines);
    }
    //#elif MC >= 1.20.5
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> lines, TooltipFlag flag) {
        addLines(stack, lines::add);
    }
    //#else
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> lines, TooltipFlag flag) {
        addLines(stack, lines::add);
    }
    //#endif

    private static void addLines(ItemStack stack, Consumer<Component> lines) {
        PatternTooltip.add(stack, lines);
    }

    //#if MC >= 1.20.5
    // pieces and hoops from a 1.20.4 (or older) world
    @Override
    //#if MC >= 1.21.5
    public void inventoryTick(ItemStack stack, ServerLevel level, Entity owner, @Nullable EquipmentSlot slot) {
        PieceData.upgrade(stack);
    }
    //#else
    public void inventoryTick(ItemStack stack, Level level, Entity owner, int slot, boolean selected) {
        PieceData.upgrade(stack);
    }
    //#endif
    //#endif
}
