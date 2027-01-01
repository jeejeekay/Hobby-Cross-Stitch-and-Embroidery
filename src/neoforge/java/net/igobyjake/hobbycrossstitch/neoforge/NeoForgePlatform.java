package net.igobyjake.hobbycrossstitch.neoforge;

import java.nio.file.Path;
import net.igobyjake.hobbycrossstitch.network.ToServer;
import net.igobyjake.hobbycrossstitch.platform.Platform;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.fml.loading.FMLPaths;

public class NeoForgePlatform implements Platform {
    @Override
    public Path configFolder() {
        return FMLPaths.CONFIGDIR.get();
    }

    @Override
    public CreativeModeTab.Builder creativeTab() {
        return CreativeModeTab.builder();
    }

    @Override
    public <T extends BlockEntity> BlockEntityType<T> blockEntityType(BlockEntityMaker<T> maker, Block block) {
        //#if MC >= 1.21.2
        return new BlockEntityType<>(maker::create, block);
        //#else
        return BlockEntityType.Builder.of(maker::create, block).build(null);
        //#endif
    }

    @Override
    public void sendToServer(ToServer message) {
        //#if MC >= 1.21.6
        net.neoforged.neoforge.client.network.ClientPacketDistributor.sendToServer(message);
        //#elif MC >= 1.20.5
        net.neoforged.neoforge.network.PacketDistributor.sendToServer(message);
        //#else
        net.neoforged.neoforge.network.PacketDistributor.SERVER.noArg().send(message);
        //#endif
    }

    @Override
    public boolean hasRenderBounds() {
        return true;
    }
}
