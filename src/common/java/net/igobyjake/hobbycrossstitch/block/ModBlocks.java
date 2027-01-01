package net.igobyjake.hobbycrossstitch.block;

import net.igobyjake.hobbycrossstitch.HobbyCrossStitch;
import net.igobyjake.hobbycrossstitch.Reg;
import net.igobyjake.hobbycrossstitch.platform.Platform;
import net.minecraft.core.registries.Registries;
//#if MC >= 1.21.2
import net.minecraft.resources.ResourceKey;
//#endif
//#if MC >= 26.4
import net.minecraft.world.level.block.sounds.BlockSoundSets;
//#else
import net.minecraft.world.level.block.SoundType;
//#endif
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;

public final class ModBlocks {
    /** A framed cross stitch, square or round (the shape is kept by its block entity, from the item). */
    public static final Reg<FramedCrossStitchBlock> FRAMED_CROSS_STITCH = Reg.add(Registries.BLOCK, "framed_cross_stitch",
            () -> new FramedCrossStitchBlock(BlockBehaviour.Properties.of()
                    //#if MC >= 1.21.2
                    .setId(ResourceKey.create(Registries.BLOCK, HobbyCrossStitch.id("framed_cross_stitch")))
                    //#endif
                    //#if MC >= 26.4
                    .sound(BlockSoundSets.WOOD)
                    //#else
                    .sound(SoundType.WOOD)
                    //#endif
                    .mapColor(MapColor.WOOD).noCollision().noOcclusion().strength(0.3F).pushReaction(PushReaction.POPPED)));

    public static final Reg<BlockEntityType<CrossStitchBlockEntity>> CROSS_STITCH_ENTITY = Reg.add(Registries.BLOCK_ENTITY_TYPE, "cross_stitch",
            () -> Platform.INSTANCE.blockEntityType(CrossStitchBlockEntity::new, FRAMED_CROSS_STITCH.get()));

    private ModBlocks() {}

    public static void init() {}
}
