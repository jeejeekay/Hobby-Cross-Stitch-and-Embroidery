package net.igobyjake.hobbycrossstitch.item;

import java.util.function.Consumer;
import net.igobyjake.hobbycrossstitch.PieceData;
import net.igobyjake.hobbycrossstitch.pattern.DisplaySettings;
import net.igobyjake.hobbycrossstitch.pattern.StitchPattern;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

/** The grey lines under a hoop, cross stitch or framed piece: its title and how much is stitched. */
public final class PatternTooltip {
    private PatternTooltip() {}

    /** The pattern's title, or the usual name for a piece without one. */
    public static Component name(ItemStack stack, Component usual) {
        StitchPattern pattern = PieceData.pattern(stack);
        return pattern == null || pattern.title().isEmpty() ? usual : Component.literal(pattern.title());
    }

    public static void add(ItemStack stack, Consumer<Component> lines) {
        StitchPattern pattern = PieceData.pattern(stack);
        if (pattern == null) return;
        if (!pattern.title().isEmpty()) {
            lines.accept(Component.literal(pattern.title()).withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
        }
        if (pattern.isBlank()) {
            lines.accept(Component.translatable("tooltip.hobbycrossstitch.blank").withStyle(ChatFormatting.GRAY));
        } else {
            lines.accept(Component.translatable("tooltip.hobbycrossstitch.stitches", pattern.stitchCount(), pattern.colorCount()).withStyle(ChatFormatting.GRAY));
            if (pattern.lineCount() > 0) {
                lines.accept(Component.translatable("tooltip.hobbycrossstitch.lines", pattern.lineCount()).withStyle(ChatFormatting.GRAY));
            }
        }
        DisplaySettings display = PieceData.display(stack);
        if (display.scale() != 0) {
            lines.accept(Component.translatable("tooltip.hobbycrossstitch.size", Math.round(display.stitchesPerBlock())).withStyle(ChatFormatting.GRAY));
        }
    }
}
