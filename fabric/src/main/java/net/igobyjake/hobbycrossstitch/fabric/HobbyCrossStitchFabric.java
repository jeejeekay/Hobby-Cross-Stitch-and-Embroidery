package net.igobyjake.hobbycrossstitch.fabric;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.igobyjake.hobbycrossstitch.HobbyCrossStitch;
import net.igobyjake.hobbycrossstitch.Reg;
import net.igobyjake.hobbycrossstitch.network.SaveHoopMessage;
import net.igobyjake.hobbycrossstitch.network.SetDisplayMessage;
import net.igobyjake.hobbycrossstitch.network.ToServer;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;

/** Where Fabric starts the mod. */
public class HobbyCrossStitchFabric implements ModInitializer {
    @Override
    public void onInitialize() {
        HobbyCrossStitch.init();
        for (Reg<?> entry : Reg.ALL) register(entry);

        var toServer = PayloadTypeRegistry.playC2S();
        toServer.register(SaveHoopMessage.TYPE, SaveHoopMessage.CODEC);
        toServer.register(SetDisplayMessage.TYPE, SetDisplayMessage.CODEC);
        // (these run on the server's own thread)
        ServerPlayNetworking.registerGlobalReceiver(SaveHoopMessage.TYPE, (message, context) -> message.receive(context.player()));
        ServerPlayNetworking.registerGlobalReceiver(SetDisplayMessage.TYPE, (message, context) -> message.receive(context.player()));
    }

    @SuppressWarnings("unchecked") // each entry knows its own registry
    private static <T> void register(Reg<T> entry) {
        ResourceLocation name = entry.registry().location();
        Registry<T> registry = (Registry<T>) BuiltInRegistries.REGISTRY.getValue(name);
        Registry.register(registry, entry.id(), entry.make());
    }
}
