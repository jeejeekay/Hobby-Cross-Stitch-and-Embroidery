package net.igobyjake.hobbycrossstitch.forge;

import net.igobyjake.hobbycrossstitch.block.ModBlocks;
import net.igobyjake.hobbycrossstitch.client.ClientSetup;
import net.igobyjake.hobbycrossstitch.client.CrossStitchRenderer;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.eventbus.api.IEventBus;

/** The client-only half on Forge. Never loaded on a dedicated server. */
final class ForgeClient {
    private ForgeClient() {}

    static void init(IEventBus modBus) {
        ClientSetup.init();
        modBus.addListener((EntityRenderersEvent.RegisterRenderers event) ->
                event.registerBlockEntityRenderer(ModBlocks.CROSS_STITCH_ENTITY.get(), CrossStitchRenderer::new));
    }
}
