package net.igobyjake.hobbycrossstitch.block;

import net.igobyjake.hobbycrossstitch.HobbyCrossStitch;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class ModBlocks {
    public static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(ForgeRegistries.BLOCKS, HobbyCrossStitch.MOD_ID);
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES = DeferredRegister.create(ForgeRegistries.BLOCK_ENTITY_TYPES, HobbyCrossStitch.MOD_ID);

    /** A framed cross stitch, square or round (the shape is kept by its block entity, from the item). */
    public static final RegistryObject<FramedCrossStitchBlock> FRAMED_CROSS_STITCH = BLOCKS.register("framed_cross_stitch",
            () -> new FramedCrossStitchBlock(BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).noCollission().noOcclusion()
                    .strength(0.3F).sound(SoundType.WOOD).pushReaction(PushReaction.DESTROY)));

    public static final RegistryObject<BlockEntityType<CrossStitchBlockEntity>> CROSS_STITCH_ENTITY = BLOCK_ENTITIES.register("cross_stitch",
            () -> BlockEntityType.Builder.of(CrossStitchBlockEntity::new, FRAMED_CROSS_STITCH.get()).build(null));

    private ModBlocks() {}
}
