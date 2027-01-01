package net.igobyjake.hobbycrossstitch.item;

//#if MC < 1.21.5
import java.util.List;
//#endif
import java.util.function.Consumer;
import net.igobyjake.hobbycrossstitch.PieceData;
import net.igobyjake.hobbycrossstitch.pattern.StitchPattern;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
//#if MC >= 1.21.2
import net.minecraft.world.InteractionResult;
//#else
import net.minecraft.world.InteractionResultHolder;
//#endif
//#if MC >= 1.20.5
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.entity.Entity;
//#endif
//#if MC >= 1.21.5
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.component.TooltipDisplay;
//#endif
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
    //#if MC >= 1.21.2
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!PieceData.hasPattern(stack)) return InteractionResult.PASS;
        ItemStack left = backOnHoop(level, player, hand, stack);
        if (left != null) return InteractionResult.SUCCESS.heldItemTransformedTo(left);
        if (level.isClientSide()) openDisplayScreen.accept(hand);
        return InteractionResult.SUCCESS;
    }
    //#else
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
    //#endif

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
        //#if MC >= 1.20.5
        // it is called what its pattern is called (a name from an anvil still comes first)
        if (!pattern.title().isEmpty()) stack.set(DataComponents.ITEM_NAME, Component.literal(pattern.title()));
        //#endif
        return stack;
    }

    //#if MC < 1.20.5
    /** A piece is called what its pattern is called (a name from an anvil still comes first). */
    @Override
    public Component getName(ItemStack stack) {
        return PatternTooltip.name(stack, super.getName(stack));
    }
    //#endif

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
        if (PieceData.hasPattern(stack)) lines.accept(Component.translatable("tooltip.hobbycrossstitch.back_on_hoop").withStyle(ChatFormatting.DARK_GRAY));
    }

    //#if MC >= 1.20.5
    // pieces and hoops from a 1.20.4 (or older) world
    @Override
    //#if MC >= 1.21.5
    public void inventoryTick(ItemStack stack, ServerLevel level, Entity owner, @Nullable EquipmentSlot slot) {
        upgrade(stack);
    }
    //#else
    public void inventoryTick(ItemStack stack, Level level, Entity owner, int slot, boolean selected) {
        upgrade(stack);
    }
    //#endif
    //#endif

    //#if MC >= 1.20.5
    private static void upgrade(ItemStack stack) {
        boolean had = PieceData.hasPattern(stack);
        PieceData.upgrade(stack);
        StitchPattern pattern = had ? null : PieceData.pattern(stack);
        if (pattern != null && !pattern.title().isEmpty()) stack.set(DataComponents.ITEM_NAME, Component.literal(pattern.title()));
    }
    //#endif
}
