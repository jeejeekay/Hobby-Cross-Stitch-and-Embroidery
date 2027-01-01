package net.igobyjake.hobbycrossstitch.block;

import com.mojang.serialization.Codec;
import net.igobyjake.hobbycrossstitch.ModComponents;
import net.igobyjake.hobbycrossstitch.PieceData;
import net.igobyjake.hobbycrossstitch.item.ModItems;
import net.igobyjake.hobbycrossstitch.pattern.DisplaySettings;
import net.igobyjake.hobbycrossstitch.pattern.StitchPattern;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentGetter;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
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
        stack.applyComponents(this.collectComponents());
        return stack;
    }

    // The item's components are handed over, and back, by the game itself.
    @Override
    protected void applyImplicitComponents(DataComponentGetter components) {
        super.applyImplicitComponents(components);
        pattern = components.getOrDefault(ModComponents.PATTERN.get(), StitchPattern.EMPTY);
        display = components.getOrDefault(ModComponents.DISPLAY.get(), DisplaySettings.DEFAULT);
        round = components.getOrDefault(ModComponents.ROUND.get(), false);
    }

    @Override
    protected void collectImplicitComponents(DataComponentMap.Builder components) {
        super.collectImplicitComponents(components);
        components.set(ModComponents.PATTERN.get(), pattern);
        if (!display.equals(DisplaySettings.DEFAULT)) components.set(ModComponents.DISPLAY.get(), display);
        if (round) components.set(ModComponents.ROUND.get(), true);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        put(tag, PieceData.PATTERN, StitchPattern.CODEC, pattern);
        put(tag, PieceData.DISPLAY, ModComponents.DISPLAY_CODEC, display);
        tag.putBoolean(PieceData.ROUND, round);
    }

    private static <T> void put(CompoundTag tag, String name, Codec<T> codec, T value) {
        codec.encodeStart(NbtOps.INSTANCE, value).result().ifPresent(data -> tag.put(name, data));
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        StitchPattern saved = PieceData.read(StitchPattern.CODEC, tag.get(PieceData.PATTERN));
        DisplaySettings framing = PieceData.read(ModComponents.DISPLAY_CODEC, tag.get(PieceData.DISPLAY));
        pattern = saved == null ? StitchPattern.EMPTY : saved;
        display = framing == null ? DisplaySettings.DEFAULT : framing;
        round = Boolean.TRUE.equals(PieceData.read(Codec.BOOL, tag.get(PieceData.ROUND)));
    }

    @Override
    public void removeComponentsFromTag(CompoundTag tag) {
        tag.remove(PieceData.PATTERN);
        tag.remove(PieceData.DISPLAY);
        tag.remove(PieceData.ROUND);
    }

    // The client needs the pattern to draw the picture, so it is sent with the chunk and on every change.
    @Override
    public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        return this.saveWithoutMetadata(registries);
    }
}
