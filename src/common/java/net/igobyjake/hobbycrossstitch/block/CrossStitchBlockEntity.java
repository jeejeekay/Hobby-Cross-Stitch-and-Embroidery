package net.igobyjake.hobbycrossstitch.block;

//#if MC >= 1.20.5
import com.mojang.serialization.Codec;
import net.igobyjake.hobbycrossstitch.ModComponents;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.nbt.NbtOps;
//#endif
//#if MC >= 1.21.5
import net.minecraft.core.component.DataComponentGetter;
//#endif
//#if MC >= 1.21.6
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
//#endif
//#if MC >= 26.4
import net.minecraft.core.HolderGetter;
//#endif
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
    //#if MC < 1.20.5
    /** The name it was given on an anvil, if any, so it is still there when the piece is taken down. */
    private @Nullable Component customName;
    //#endif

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
        //#if MC >= 1.20.5
        stack.applyComponents(this.collectComponents());
        //#else
        PieceData.setPattern(stack, pattern);
        PieceData.setDisplay(stack, display);
        PieceData.setRound(stack, round);
        if (customName != null) stack.setHoverName(customName);
        //#endif
        return stack;
    }

    //#if MC < 1.20.5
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
    //#else
    // The item's components are handed over, and back, by the game itself.
    @Override
    //#if MC >= 1.21.5
    protected void applyImplicitComponents(DataComponentGetter components) {
    //#else
    protected void applyImplicitComponents(BlockEntity.DataComponentInput components) {
    //#endif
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

    //#if MC >= 1.21.6
    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.store(PieceData.PATTERN, StitchPattern.CODEC, pattern);
        output.store(PieceData.DISPLAY, ModComponents.DISPLAY_CODEC, display);
        output.putBoolean(PieceData.ROUND, round);
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        pattern = input.read(PieceData.PATTERN, StitchPattern.CODEC).orElse(StitchPattern.EMPTY);
        display = input.read(PieceData.DISPLAY, ModComponents.DISPLAY_CODEC).orElse(DisplaySettings.DEFAULT);
        round = input.getBooleanOr(PieceData.ROUND, false);
    }

    @Override
    public void removeComponentsFromTag(ValueOutput output) {
        output.discard(PieceData.PATTERN);
        output.discard(PieceData.DISPLAY);
        output.discard(PieceData.ROUND);
    }
    //#else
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
    //#endif
    //#endif

    // The client needs the pattern to draw the picture, so it is sent with the chunk and on every change.
    @Override
    public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    //#if MC >= 26.4
    public CompoundTag getUpdateTag(HolderGetter.Provider registries) {
        return this.saveWithoutMetadata(registries);
    }
    //#elif MC >= 1.20.5
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        return this.saveWithoutMetadata(registries);
    }
    //#else
    public CompoundTag getUpdateTag() {
        return this.saveWithoutMetadata();
    }
    //#endif
}
