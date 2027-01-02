package net.igobyjake.hobbycrossstitch;

import java.util.function.Consumer;
import net.igobyjake.hobbycrossstitch.pattern.DisplaySettings;
import net.igobyjake.hobbycrossstitch.pattern.StitchPattern;
//#if MC >= 1.20.5
import com.mojang.serialization.Codec;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.NbtOps;
import net.minecraft.world.item.component.CustomData;
//#endif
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

    //#if MC >= 1.20.5
    /** The stitches on this item's cloth, or null when it has no cloth (an empty hoop). */
    public static @Nullable StitchPattern pattern(ItemStack stack) {
        return stack.get(ModComponents.PATTERN.get());
    }

    public static boolean hasPattern(ItemStack stack) {
        return stack.has(ModComponents.PATTERN.get());
    }

    public static void setPattern(ItemStack stack, @Nullable StitchPattern pattern) {
        if (pattern == null) stack.remove(ModComponents.PATTERN.get());
        else stack.set(ModComponents.PATTERN.get(), pattern);
    }

    public static DisplaySettings display(ItemStack stack) {
        return stack.getOrDefault(ModComponents.DISPLAY.get(), DisplaySettings.DEFAULT);
    }

    public static void setDisplay(ItemStack stack, DisplaySettings display) {
        if (display.equals(DisplaySettings.DEFAULT)) stack.remove(ModComponents.DISPLAY.get());
        else stack.set(ModComponents.DISPLAY.get(), display);
    }

    /** True when a hoop or piece is round. Square is the default. */
    public static boolean isRound(ItemStack stack) {
        return stack.getOrDefault(ModComponents.ROUND.get(), false);
    }

    public static void setRound(ItemStack stack, boolean round) {
        if (round) stack.set(ModComponents.ROUND.get(), true);
        else stack.remove(ModComponents.ROUND.get());
    }

    /**
     * An item from a world last played on 1.20.4 or older: the game keeps what it knew as plain "custom data",
     * and here that becomes our components. Called every tick for items being carried, so it gives up quickly.
     */
    public static void upgrade(ItemStack stack) {
        CustomData custom = stack.get(DataComponents.CUSTOM_DATA);
        if (custom == null) return;
        CompoundTag all = custom.copyTag();
        if (!(all.get(HobbyCrossStitch.MOD_ID) instanceof CompoundTag old)) return;
        if (!hasPattern(stack)) {
            StitchPattern pattern = read(StitchPattern.CODEC, old.get(PATTERN));
            DisplaySettings display = read(ModComponents.DISPLAY_CODEC, old.get(DISPLAY));
            Boolean round = read(Codec.BOOL, old.get(ROUND));
            setPattern(stack, pattern);
            if (display != null) setDisplay(stack, display);
            if (round != null) setRound(stack, round);
        }
        all.remove(HobbyCrossStitch.MOD_ID);
        CustomData.set(DataComponents.CUSTOM_DATA, stack, all);
    }

    /** What is saved there, or null when it is missing or makes no sense. */
    public static <T> @Nullable T read(Codec<T> codec, @Nullable Tag tag) {
        return tag == null ? null : codec.parse(NbtOps.INSTANCE, tag).result().orElse(null);
    }
    //#else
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
    //#endif
}
