package net.igobyjake.hobbycrossstitch.neoforge;

import net.igobyjake.hobbycrossstitch.HobbyCrossStitch;
import net.igobyjake.hobbycrossstitch.Reg;
import net.igobyjake.hobbycrossstitch.network.SaveHoopMessage;
import net.igobyjake.hobbycrossstitch.network.SetDisplayMessage;
import net.igobyjake.hobbycrossstitch.network.ToServer;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
//#if MC >= 1.20.5
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.minecraft.server.level.ServerPlayer;
//#else
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlerEvent;
import net.neoforged.neoforge.network.registration.IPayloadRegistrar;
//#endif
import net.neoforged.neoforge.registries.RegisterEvent;

/** Where NeoForge starts the mod. */
@Mod(HobbyCrossStitch.MOD_ID)
public class HobbyCrossStitchNeoForge {
    public HobbyCrossStitchNeoForge(IEventBus modBus, Dist side) {
        HobbyCrossStitch.init();
        modBus.addListener(HobbyCrossStitchNeoForge::register);
        modBus.addListener(HobbyCrossStitchNeoForge::registerMessages);
        if (side.isClient()) NeoForgeClient.init(modBus);
    }

    @SuppressWarnings({"unchecked", "rawtypes"}) // each entry knows its own registry
    private static void register(RegisterEvent event) {
        for (Reg entry : Reg.ALL) {
            if (entry.registry().equals(event.getRegistryKey())) event.register(entry.registry(), entry.id(), entry::make);
        }
        // worlds from before finished pieces came framed
        if (event.getRegistryKey().equals(Registries.ITEM)) BuiltInRegistries.ITEM.addAlias(HobbyCrossStitch.id("cross_stitch"), HobbyCrossStitch.id("framed_cross_stitch"));
    }

    //#if MC >= 1.20.5
    private static void registerMessages(RegisterPayloadHandlersEvent event) {
        event.registrar(ToServer.VERSION)
                .playToServer(SaveHoopMessage.TYPE, SaveHoopMessage.CODEC, (message, context) -> message.receive((ServerPlayer) context.player()))
                .playToServer(SetDisplayMessage.TYPE, SetDisplayMessage.CODEC, (message, context) -> message.receive((ServerPlayer) context.player()));
    }
    //#else
    private static void registerMessages(RegisterPayloadHandlerEvent event) {
        IPayloadRegistrar registrar = event.registrar(HobbyCrossStitch.MOD_ID).versioned(ToServer.VERSION);
        message(registrar, SaveHoopMessage.ID, SaveHoopMessage::new);
        message(registrar, SetDisplayMessage.ID, SetDisplayMessage::new);
    }

    private static <T extends ToServer> void message(IPayloadRegistrar registrar, net.minecraft.resources.Identifier id, FriendlyByteBuf.Reader<T> read) {
        registrar.play(id, read, handlers -> handlers.server((message, context) -> context.workHandler().execute(() -> {
            if (context.player().orElse(null) instanceof ServerPlayer player) message.receive(player);
        })));
    }
    //#endif
}
