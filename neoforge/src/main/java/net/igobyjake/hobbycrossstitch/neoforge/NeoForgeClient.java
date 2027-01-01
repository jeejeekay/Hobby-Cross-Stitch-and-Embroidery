package net.igobyjake.hobbycrossstitch.neoforge;

import net.igobyjake.hobbycrossstitch.block.ModBlocks;
import net.igobyjake.hobbycrossstitch.client.ClientSetup;
import net.igobyjake.hobbycrossstitch.client.CrossStitchRenderer;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

/** The client-only half on NeoForge. Never loaded on a dedicated server. */
final class NeoForgeClient {
    private NeoForgeClient() {}

    static void init(IEventBus modBus) {
        ClientSetup.init();
        modBus.addListener((EntityRenderersEvent.RegisterRenderers event) ->
                event.registerBlockEntityRenderer(ModBlocks.CROSS_STITCH_ENTITY.get(), CrossStitchRenderer::new));
    }
}
