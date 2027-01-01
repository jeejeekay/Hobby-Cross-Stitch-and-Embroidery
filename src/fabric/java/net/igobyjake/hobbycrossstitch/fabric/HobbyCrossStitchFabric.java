package net.igobyjake.hobbycrossstitch.fabric;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
//#if MC >= 1.20.5
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
//#else
import java.util.function.Function;
import net.minecraft.network.FriendlyByteBuf;
//#endif
import net.igobyjake.hobbycrossstitch.HobbyCrossStitch;
import net.igobyjake.hobbycrossstitch.Reg;
import net.igobyjake.hobbycrossstitch.network.SaveHoopMessage;
import net.igobyjake.hobbycrossstitch.network.SetDisplayMessage;
import net.igobyjake.hobbycrossstitch.network.ToServer;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;

/** Where Fabric starts the mod. */
public class HobbyCrossStitchFabric implements ModInitializer {
    @Override
    public void onInitialize() {
        HobbyCrossStitch.init();
        for (Reg<?> entry : Reg.ALL) register(entry);

        //#if MC >= 1.20.5
        //#if MC >= 26.1
        var toServer = PayloadTypeRegistry.serverboundPlay();
        //#else
        var toServer = PayloadTypeRegistry.playC2S();
        //#endif
        toServer.register(SaveHoopMessage.TYPE, SaveHoopMessage.CODEC);
        toServer.register(SetDisplayMessage.TYPE, SetDisplayMessage.CODEC);
        // (these run on the server's own thread)
        ServerPlayNetworking.registerGlobalReceiver(SaveHoopMessage.TYPE, (message, context) -> message.receive(context.player()));
        ServerPlayNetworking.registerGlobalReceiver(SetDisplayMessage.TYPE, (message, context) -> message.receive(context.player()));
        //#else
        message(SaveHoopMessage.ID, SaveHoopMessage::new);
        message(SetDisplayMessage.ID, SetDisplayMessage::new);
        //#endif
    }

    //#if MC < 1.20.5
    private static void message(Identifier id, Function<FriendlyByteBuf, ? extends ToServer> read) {
        ServerPlayNetworking.registerGlobalReceiver(id, (server, player, listener, buffer, sender) -> {
            ToServer message = read.apply(buffer);
            server.execute(() -> message.receive(player));
        });
    }
    //#endif

    @SuppressWarnings("unchecked") // each entry knows its own registry
    private static <T> void register(Reg<T> entry) {
        //#if MC >= 1.21.11
        Identifier name = entry.registry().identifier();
        //#else
        Identifier name = entry.registry().location();
        //#endif
        //#if MC >= 1.21.2
        Registry<T> registry = (Registry<T>) BuiltInRegistries.REGISTRY.getValue(name);
        //#else
        Registry<T> registry = (Registry<T>) BuiltInRegistries.REGISTRY.get(name);
        //#endif
        Registry.register(registry, entry.id(), entry.make());
    }
}
