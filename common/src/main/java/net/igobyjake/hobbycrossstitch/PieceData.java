package net.igobyjake.hobbycrossstitch;

import java.util.function.Consumer;
import net.igobyjake.hobbycrossstitch.pattern.DisplaySettings;
import net.igobyjake.hobbycrossstitch.pattern.StitchPattern;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

/**
 * What a hoop or a finished cross stitch remembers: {@code pattern} (the stitches), {@code display} (how it
 * is framed) and {@code round} (its shape). Up to Minecraft 1.20.4 items keep these in their NBT under
 * {@code hobbycrossstitch}; from 1.20.5 on they are data components with the same names. A hung piece's
 * block entity saves the same three on every version, so a world can be moved up.
 *
 * <p>Defaults are stored as nothing at all, so untouched pieces still stack together.
 */
public final class PieceData {
    public static final String PATTERN = "pattern";
    public static final String DISPLAY = "display";
    public static final String ROUND = "round";

    private PieceData() {}

    // ---------------------------------------------------------------- on items

    /** The stitches on this item's cloth, or null when it has no cloth (an empty hoop). */
    public static @Nullable StitchPattern pattern(ItemStack stack) {
        CompoundTag tag = stack.getTagElement(HobbyCrossStitch.MOD_ID);
        return tag == null ? null : readPattern(tag);
    }

    public static boolean hasPattern(ItemStack stack) {
        CompoundTag tag = stack.getTagElement(HobbyCrossStitch.MOD_ID);
        return tag != null && tag.contains(PATTERN, Tag.TAG_COMPOUND);
    }

    public static void setPattern(ItemStack stack, @Nullable StitchPattern pattern) {
        change(stack, tag -> writePattern(tag, pattern));
    }

    public static DisplaySettings display(ItemStack stack) {
        CompoundTag tag = stack.getTagElement(HobbyCrossStitch.MOD_ID);
        return tag == null ? DisplaySettings.DEFAULT : readDisplay(tag);
    }

    public static void setDisplay(ItemStack stack, DisplaySettings display) {
        change(stack, tag -> writeDisplay(tag, display));
    }

    /** True when a hoop or piece is round. Square is the default. */
    public static boolean isRound(ItemStack stack) {
        CompoundTag tag = stack.getTagElement(HobbyCrossStitch.MOD_ID);
        return tag != null && tag.getBoolean(ROUND);
    }

    public static void setRound(ItemStack stack, boolean round) {
        change(stack, tag -> writeRound(tag, round));
    }

    private static void change(ItemStack stack, Consumer<CompoundTag> change) {
        CompoundTag tag = stack.getTagElement(HobbyCrossStitch.MOD_ID);
        tag = tag == null ? new CompoundTag() : tag.copy();
        change.accept(tag);
        if (tag.isEmpty()) stack.removeTagKey(HobbyCrossStitch.MOD_ID);
        else stack.addTagElement(HobbyCrossStitch.MOD_ID, tag);
    }

    // ---------------------------------------------------------------- on any compound (items and block entities)

    public static @Nullable StitchPattern readPattern(CompoundTag tag) {
        if (!tag.contains(PATTERN, Tag.TAG_COMPOUND)) return null;
        return StitchPattern.fromBytes(tag.getCompound(PATTERN).getByteArray("data"));
    }

    public static void writePattern(CompoundTag tag, @Nullable StitchPattern pattern) {
        if (pattern == null) {
            tag.remove(PATTERN);
            return;
        }
        CompoundTag data = new CompoundTag();
        data.putByteArray("data", pattern.bytes());
        tag.put(PATTERN, data);
    }

    public static DisplaySettings readDisplay(CompoundTag tag) {
        if (!tag.contains(DISPLAY, Tag.TAG_COMPOUND)) return DisplaySettings.DEFAULT;
        CompoundTag data = tag.getCompound(DISPLAY);
        int[] trim = data.getIntArray("trim");
        if (trim.length == 4) return new DisplaySettings(data.getInt("scale"), trim[0], trim[1], trim[2], trim[3]);
        // saved before each side of the frame had its own number
        return DisplaySettings.of(data.getInt("scale"), data.contains("margin", Tag.TAG_ANY_NUMERIC) ? data.getInt("margin") : 1, data.getInt("dx"), data.getInt("dy"));
    }

    public static void writeDisplay(CompoundTag tag, DisplaySettings display) {
        if (display.equals(DisplaySettings.DEFAULT)) {
            tag.remove(DISPLAY);
            return;
        }
        CompoundTag data = new CompoundTag();
        data.putInt("scale", display.scale());
        data.putIntArray("trim", new int[] { display.left(), display.top(), display.right(), display.bottom() });
        tag.put(DISPLAY, data);
    }

    public static void writeRound(CompoundTag tag, boolean round) {
        if (round) tag.putBoolean(ROUND, true);
        else tag.remove(ROUND);
    }
}
