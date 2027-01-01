package net.igobyjake.hobbycrossstitch.forge;

import java.nio.file.Path;
import java.util.Optional;
import java.util.function.Function;
import net.igobyjake.hobbycrossstitch.HobbyCrossStitch;
import net.igobyjake.hobbycrossstitch.network.SaveHoopMessage;
import net.igobyjake.hobbycrossstitch.network.SetDisplayMessage;
import net.igobyjake.hobbycrossstitch.network.ToServer;
import net.igobyjake.hobbycrossstitch.platform.Platform;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraftforge.fml.loading.FMLPaths;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.simple.SimpleChannel;

public class ForgePlatform implements Platform {
    private static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            HobbyCrossStitch.id("main"), () -> ToServer.VERSION, ToServer.VERSION::equals, ToServer.VERSION::equals);

    static void registerMessages() {
        message(0, SaveHoopMessage.class, SaveHoopMessage::new);
        message(1, SetDisplayMessage.class, SetDisplayMessage::new);
    }

    private static <T extends ToServer> void message(int number, Class<T> type, Function<FriendlyByteBuf, T> read) {
        CHANNEL.registerMessage(number, type, ToServer::write, read, (message, context) -> {
            context.get().enqueueWork(() -> {
                ServerPlayer player = context.get().getSender();
                if (player != null) message.receive(player);
            });
            context.get().setPacketHandled(true);
        }, Optional.of(NetworkDirection.PLAY_TO_SERVER));
    }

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
        return BlockEntityType.Builder.of(maker::create, block).build(null);
    }

    @Override
    public void sendToServer(ToServer message) {
        CHANNEL.sendToServer(message);
    }

    @Override
    public boolean hasRenderBounds() {
        return true;
    }
}
