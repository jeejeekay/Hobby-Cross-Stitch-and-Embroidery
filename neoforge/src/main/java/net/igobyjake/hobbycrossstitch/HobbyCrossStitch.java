package net.igobyjake.hobbycrossstitch;

import net.igobyjake.hobbycrossstitch.block.ModBlocks;
import net.igobyjake.hobbycrossstitch.item.ModItems;
import net.igobyjake.hobbycrossstitch.network.SaveHoopPayload;
import net.igobyjake.hobbycrossstitch.network.SetDisplayPayload;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

@Mod(HobbyCrossStitch.MOD_ID)
public class HobbyCrossStitch {
    public static final String MOD_ID = "hobbycrossstitch";

    public HobbyCrossStitch(IEventBus modBus) {
        ModComponents.COMPONENTS.register(modBus);
        ModBlocks.BLOCKS.register(modBus);
        ModBlocks.BLOCK_ENTITIES.register(modBus);
        ModItems.ITEMS.register(modBus);
        ModItems.TABS.register(modBus);
        modBus.addListener(HobbyCrossStitch::registerPayloads);
    }

    private static void registerPayloads(RegisterPayloadHandlersEvent event) {
        event.registrar("3")
                .playToServer(SaveHoopPayload.TYPE, SaveHoopPayload.STREAM_CODEC, SaveHoopPayload::handle)
                .playToServer(SetDisplayPayload.TYPE, SetDisplayPayload.STREAM_CODEC, SetDisplayPayload::handle);
    }
}
