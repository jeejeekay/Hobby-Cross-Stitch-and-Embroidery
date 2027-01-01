package net.igobyjake.hobbycrossstitch.fabric;

import java.util.function.Function;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.igobyjake.hobbycrossstitch.HobbyCrossStitch;
import net.igobyjake.hobbycrossstitch.Reg;
import net.igobyjake.hobbycrossstitch.network.SaveHoopMessage;
import net.igobyjake.hobbycrossstitch.network.SetDisplayMessage;
import net.igobyjake.hobbycrossstitch.network.ToServer;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;

/** Where Fabric starts the mod. */
public class HobbyCrossStitchFabric implements ModInitializer {
    @Override
    public void onInitialize() {
        HobbyCrossStitch.init();
        for (Reg<?> entry : Reg.ALL) register(entry);

        message(SaveHoopMessage.ID, SaveHoopMessage::new);
        message(SetDisplayMessage.ID, SetDisplayMessage::new);
    }

    private static void message(ResourceLocation id, Function<FriendlyByteBuf, ? extends ToServer> read) {
        ServerPlayNetworking.registerGlobalReceiver(id, (server, player, listener, buffer, sender) -> {
            ToServer message = read.apply(buffer);
            server.execute(() -> message.receive(player));
        });
    }

    @SuppressWarnings("unchecked") // each entry knows its own registry
    private static <T> void register(Reg<T> entry) {
        ResourceLocation name = entry.registry().location();
        Registry<T> registry = (Registry<T>) BuiltInRegistries.REGISTRY.get(name);
        Registry.register(registry, entry.id(), entry.make());
    }
}
