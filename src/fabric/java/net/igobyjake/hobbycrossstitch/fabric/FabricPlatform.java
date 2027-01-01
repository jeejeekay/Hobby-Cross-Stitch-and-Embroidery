package net.igobyjake.hobbycrossstitch.fabric;

import java.nio.file.Path;
import java.util.function.Consumer;
//#if MC >= 26.1
import net.fabricmc.fabric.api.creativetab.v1.FabricCreativeModeTab;
//#else
import net.fabricmc.fabric.api.itemgroup.v1.FabricItemGroup;
//#endif
import net.fabricmc.fabric.api.object.builder.v1.block.entity.FabricBlockEntityTypeBuilder;
import net.fabricmc.loader.api.FabricLoader;
import net.igobyjake.hobbycrossstitch.network.ToServer;
import net.igobyjake.hobbycrossstitch.platform.Platform;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;

public class FabricPlatform implements Platform {
    /** Set by the client half. */
    static Consumer<ToServer> sender = message -> {};

    @Override
    public Path configFolder() {
        return FabricLoader.getInstance().getConfigDir();
    }

    @Override
    public CreativeModeTab.Builder creativeTab() {
        //#if MC >= 26.1
        return FabricCreativeModeTab.builder();
        //#else
        return FabricItemGroup.builder();
        //#endif
    }

    @Override
    public <T extends BlockEntity> BlockEntityType<T> blockEntityType(BlockEntityMaker<T> maker, Block block) {
        return FabricBlockEntityTypeBuilder.<T>create(maker::create, block).build();
    }

    @Override
    public void sendToServer(ToServer message) {
        sender.accept(message);
    }

    @Override
    public boolean hasRenderBounds() {
        return false;
    }
}
