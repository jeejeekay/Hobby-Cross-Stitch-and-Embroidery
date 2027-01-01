package net.igobyjake.hobbycrossstitch.block;

import net.igobyjake.hobbycrossstitch.PieceData;
import net.igobyjake.hobbycrossstitch.item.ModItems;
import net.igobyjake.hobbycrossstitch.pattern.DisplaySettings;
import net.igobyjake.hobbycrossstitch.pattern.StitchPattern;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import org.jetbrains.annotations.Nullable;

/** Remembers which pattern a framed cross stitch shows and how it is framed. Both come from, and go back to, the item. */
public class CrossStitchBlockEntity extends BlockEntity {
    private StitchPattern pattern = StitchPattern.EMPTY;
    private DisplaySettings display = DisplaySettings.DEFAULT;
    private boolean round;
    /** The name it was given on an anvil, if any, so it is still there when the piece is taken down. */
    private @Nullable Component customName;

    public CrossStitchBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlocks.CROSS_STITCH_ENTITY.get(), pos, state);
    }

    public StitchPattern getPattern() {
        return pattern;
    }

    public DisplaySettings getDisplay() {
        return display;
    }

    public boolean isRound() {
        return round;
    }

    /**
     * How much room the picture takes. A piece can be bigger than its block (bigger stitch sizes) and a standing
     * one leans out of it, so it has to stay drawn while its own block is off screen. Forge asks for this by this
     * very name; NeoForge asks the renderer, which asks here.
     */
    public AABB getRenderBoundingBox() {
        float reach = 1F + Math.max(1F, display.scaleFactor()) * 1.5F;
        return new AABB(worldPosition).inflate(reach);
    }

    /** The item this piece came from (the loot table makes the same one when the block is broken). */
    public ItemStack toItem() {
        ItemStack stack = new ItemStack(ModItems.FRAMED_CROSS_STITCH.get());
        PieceData.setPattern(stack, pattern);
        PieceData.setDisplay(stack, display);
        PieceData.setRound(stack, round);
        if (customName != null) stack.setHoverName(customName);
        return stack;
    }

    /** Takes over what the item being placed holds. An item with nothing on it leaves the block entity alone. */
    public void setFromItem(ItemStack stack) {
        StitchPattern onItem = PieceData.pattern(stack);
        if (onItem != null) {
            pattern = onItem;
            display = PieceData.display(stack);
            round = PieceData.isRound(stack);
        }
        CompoundTag names = stack.getTagElement("display");
        customName = names != null && names.contains("Name", Tag.TAG_STRING) ? Component.Serializer.fromJson(names.getString("Name")) : customName;
        setChanged();
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        PieceData.writePattern(tag, pattern);
        PieceData.writeDisplay(tag, display);
        PieceData.writeRound(tag, round);
        if (customName != null) tag.putString("CustomName", Component.Serializer.toJson(customName));
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        StitchPattern saved = PieceData.readPattern(tag);
        pattern = saved == null ? StitchPattern.EMPTY : saved;
        display = PieceData.readDisplay(tag);
        round = tag.getBoolean(PieceData.ROUND);
        customName = tag.contains("CustomName", Tag.TAG_STRING) ? Component.Serializer.fromJson(tag.getString("CustomName")) : null;
    }

    // The client needs the pattern to draw the picture, so it is sent with the chunk and on every change.
    @Override
    public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public CompoundTag getUpdateTag() {
        return this.saveWithoutMetadata();
    }
}
