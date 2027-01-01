package net.igobyjake.hobbycrossstitch.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
//#if MC >= 1.21.2
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ScheduledTickAccess;
//#else
import net.minecraft.world.level.LevelAccessor;
//#endif
//#if MC >= 1.20.3 and MC < 26.3
import com.mojang.serialization.MapCodec;
//#endif
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

/**
 * A framed cross stitch. It either hangs flat against the side of a block like a painting
 * ({@code standing=false}), or stands on top of a block with a prop behind it, leaning back and turned
 * to any of 16 directions like a skull or a sign ({@code standing=true}).
 *
 * <p>The picture itself is drawn by the block entity renderer from the pattern the block entity
 * holds; the block only knows how it is put up and which way it faces.
 */
//#if MC < 1.20.5
@SuppressWarnings("deprecation") // overriding these is how blocks are made in this version
//#endif
public class FramedCrossStitchBlock extends BaseEntityBlock {
    public static final BooleanProperty STANDING = BooleanProperty.create("standing");
    /**
     * The way the picture faces, in sixteenths of a turn: 0 south, 4 west, 8 north, 12 east (the
     * same numbering signs and skulls use). A hanging piece only uses those four.
     */
    public static final IntegerProperty ROTATION = IntegerProperty.create("rotation", 0, 15);

    private static final VoxelShape STANDING_SHAPE = Block.box(3, 0, 3, 13, 14, 13);
    private static final VoxelShape[] HANGING_SHAPES = {
            Block.box(0, 0, 0, 16, 16, 0.5),    // faces south, hangs on the block to the north (half a pixel thick)
            Block.box(15.5, 0, 0, 16, 16, 16),  // faces west
            Block.box(0, 0, 15.5, 16, 16, 16),  // faces north
            Block.box(0, 0, 0, 0.5, 16, 16)     // faces east
    };

    //#if MC >= 1.20.3 and MC < 26.3
    public static final MapCodec<FramedCrossStitchBlock> CODEC = simpleCodec(FramedCrossStitchBlock::new);

    @Override
    protected MapCodec<FramedCrossStitchBlock> codec() {
        return CODEC;
    }
    //#endif

    public FramedCrossStitchBlock(BlockBehaviour.Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any().setValue(STANDING, false).setValue(ROTATION, 8));
    }

    public static int rotationOf(Direction facing) {
        return (Math.round(facing.toYRot() / 22.5F)) & 15;
    }

    /** The side a hanging piece faces. */
    public static Direction facingOf(BlockState state) {
        return Direction.fromYRot(state.getValue(ROTATION) * 22.5);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(STANDING, ROTATION);
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new CrossStitchBlockEntity(pos, state);
    }

    //#if MC < 1.21.4
    // The block entity renderer draws the piece; the (empty) block model is only there for the breaking particles.
    @Override
    public RenderShape getRenderShape(BlockState state) {
        return RenderShape.ENTITYBLOCK_ANIMATED;
    }
    //#endif

    //#if MC < 1.20.5
    // Runs on both sides, so whoever places a piece sees the right picture at once.
    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (level.getBlockEntity(pos) instanceof CrossStitchBlockEntity piece) piece.setFromItem(stack);
    }
    //#endif

    // Pick block gives this very piece, not a blank one.
    @Override
    //#if MC >= 1.21.4
    public ItemStack getCloneItemStack(LevelReader level, BlockPos pos, BlockState state, boolean includeData) {
        return level.getBlockEntity(pos) instanceof CrossStitchBlockEntity piece ? piece.toItem() : super.getCloneItemStack(level, pos, state, includeData);
    //#elif MC >= 1.20.2
    public ItemStack getCloneItemStack(LevelReader level, BlockPos pos, BlockState state) {
        return level.getBlockEntity(pos) instanceof CrossStitchBlockEntity piece ? piece.toItem() : super.getCloneItemStack(level, pos, state);
    //#else
    public ItemStack getCloneItemStack(BlockGetter level, BlockPos pos, BlockState state) {
        return level.getBlockEntity(pos) instanceof CrossStitchBlockEntity piece ? piece.toItem() : super.getCloneItemStack(level, pos, state);
    //#endif
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return state.getValue(STANDING) ? STANDING_SHAPE : HANGING_SHAPES[(state.getValue(ROTATION) / 4) & 3];
    }

    /** Where the block this piece is attached to is: under a standing piece, behind a hanging one. */
    private static BlockPos supportPos(BlockState state, BlockPos pos) {
        return state.getValue(STANDING) ? pos.below() : pos.relative(facingOf(state).getOpposite());
    }

    // Unlike a painting, the support does not have to be a solid wall: glass, fences, leaves and the
    // like all hold a piece up. It only falls when there is nothing there at all.
    @Override
    public boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        return !level.getBlockState(supportPos(state, pos)).isAir();
    }

    @Override
    //#if MC >= 1.21.2
    public BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction directionToNeighbour, BlockPos neighbourPos, BlockState neighbourState, RandomSource random) {
    //#else
    public BlockState updateShape(BlockState state, Direction directionToNeighbour, BlockState neighbourState, LevelAccessor level, BlockPos pos, BlockPos neighbourPos) {
    //#endif
        if (neighbourPos.equals(supportPos(state, pos)) && !state.canSurvive(level, pos)) {
            return Blocks.AIR.defaultBlockState();
        }
        //#if MC >= 1.21.2
        return super.updateShape(state, level, ticks, pos, directionToNeighbour, neighbourPos, neighbourState, random);
        //#else
        return super.updateShape(state, directionToNeighbour, neighbourState, level, pos, neighbourPos);
        //#endif
    }

    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext context) {
        Direction face = context.getClickedFace();
        if (face.getAxis().isHorizontal()) {
            BlockState hanging = this.defaultBlockState().setValue(STANDING, false).setValue(ROTATION, rotationOf(face));
            if (hanging.canSurvive(context.getLevel(), context.getClickedPos())) return hanging;
        }
        if (face != Direction.DOWN) {
            // on top of a block: on its stand, turned to face whoever put it there
            int rotation = Math.round((context.getRotation() + 180F) / 22.5F) & 15;
            BlockState standing = this.defaultBlockState().setValue(STANDING, true).setValue(ROTATION, rotation);
            if (standing.canSurvive(context.getLevel(), context.getClickedPos())) return standing;
        }
        // anywhere else (the underside of a block, say): hang on whichever side block the player is looking towards
        for (Direction direction : context.getNearestLookingDirections()) {
            if (direction.getAxis().isHorizontal()) {
                BlockState hanging = this.defaultBlockState().setValue(STANDING, false).setValue(ROTATION, rotationOf(direction.getOpposite()));
                if (hanging.canSurvive(context.getLevel(), context.getClickedPos())) return hanging;
            }
        }
        return null;
    }

    @Override
    public BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(ROTATION, rotation.rotate(state.getValue(ROTATION), 16));
    }

    @Override
    public BlockState mirror(BlockState state, Mirror mirror) {
        return state.setValue(ROTATION, mirror.mirror(state.getValue(ROTATION), 16));
    }
}
