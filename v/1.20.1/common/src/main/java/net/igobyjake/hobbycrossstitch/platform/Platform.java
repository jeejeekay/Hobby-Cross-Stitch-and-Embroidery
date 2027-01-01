package net.igobyjake.hobbycrossstitch.platform;

import java.nio.file.Path;
import java.util.ServiceLoader;
import net.igobyjake.hobbycrossstitch.network.ToServer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

/** The few things each mod loader does its own way. Each loader's project has the class that does them. */
public interface Platform {
    Platform INSTANCE = ServiceLoader.load(Platform.class, Platform.class.getClassLoader()).findFirst()
            .orElseThrow(() -> new IllegalStateException("Hobby Cross Stitch: the part for this mod loader is missing"));

    /** The game's config folder. */
    Path configFolder();

    CreativeModeTab.Builder creativeTab();

    <T extends BlockEntity> BlockEntityType<T> blockEntityType(BlockEntityMaker<T> maker, Block block);

    /** Client only: sends one of our messages to the server. */
    void sendToServer(ToServer message);

    /** True when the loader asks a block entity how much room its picture takes, rather than going by its one block. */
    boolean hasRenderBounds();

    interface BlockEntityMaker<T extends BlockEntity> {
        T create(BlockPos pos, BlockState state);
    }
}
