package net.igobyjake.hobbycrossstitch.block;

import net.igobyjake.hobbycrossstitch.HobbyCrossStitch;
import net.igobyjake.hobbycrossstitch.Reg;
import net.igobyjake.hobbycrossstitch.platform.Platform;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.sounds.BlockSoundSets;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;

public final class ModBlocks {
    /** A framed cross stitch, square or round (the shape is kept by its block entity, from the item). */
    public static final Reg<FramedCrossStitchBlock> FRAMED_CROSS_STITCH = Reg.add(Registries.BLOCK, "framed_cross_stitch",
            () -> new FramedCrossStitchBlock(BlockBehaviour.Properties.of()
                    .setId(ResourceKey.create(Registries.BLOCK, HobbyCrossStitch.id("framed_cross_stitch")))
                    .sound(BlockSoundSets.WOOD)
                    .mapColor(MapColor.WOOD).noCollision().noOcclusion().strength(0.3F).pushReaction(PushReaction.POPPED)));

    public static final Reg<BlockEntityType<CrossStitchBlockEntity>> CROSS_STITCH_ENTITY = Reg.add(Registries.BLOCK_ENTITY_TYPE, "cross_stitch",
            () -> Platform.INSTANCE.blockEntityType(CrossStitchBlockEntity::new, FRAMED_CROSS_STITCH.get()));

    private ModBlocks() {}

    public static void init() {}
}
