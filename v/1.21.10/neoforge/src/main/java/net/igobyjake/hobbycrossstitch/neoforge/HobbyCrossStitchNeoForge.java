package net.igobyjake.hobbycrossstitch.neoforge;

import net.igobyjake.hobbycrossstitch.HobbyCrossStitch;
import net.igobyjake.hobbycrossstitch.Reg;
import net.igobyjake.hobbycrossstitch.network.SaveHoopMessage;
import net.igobyjake.hobbycrossstitch.network.SetDisplayMessage;
import net.igobyjake.hobbycrossstitch.network.ToServer;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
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

    private static void registerMessages(RegisterPayloadHandlersEvent event) {
        event.registrar(ToServer.VERSION)
                .playToServer(SaveHoopMessage.TYPE, SaveHoopMessage.CODEC, (message, context) -> message.receive((ServerPlayer) context.player()))
                .playToServer(SetDisplayMessage.TYPE, SetDisplayMessage.CODEC, (message, context) -> message.receive((ServerPlayer) context.player()));
    }
}
