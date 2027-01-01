package net.igobyjake.hobbycrossstitch.neoforge;

import net.igobyjake.hobbycrossstitch.block.ModBlocks;
import net.igobyjake.hobbycrossstitch.client.ClientSetup;
import net.igobyjake.hobbycrossstitch.client.CrossStitchRenderer;
//#if MC >= 26.4
import net.igobyjake.hobbycrossstitch.block.CrossStitchBlockEntity;
import net.minecraft.client.core.registries.ClientRegistries;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.neoforged.neoforge.registries.RegisterEvent;
//#else
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
//#endif
import net.neoforged.bus.api.IEventBus;

/** The client-only half on NeoForge. Never loaded on a dedicated server. */
final class NeoForgeClient {
    private NeoForgeClient() {}

    static void init(IEventBus modBus) {
        ClientSetup.init();
        //#if MC >= 26.4
        BlockEntityRendererProvider<CrossStitchBlockEntity, CrossStitchRenderer.State> renderer = CrossStitchRenderer::new;
        modBus.addListener((RegisterEvent event) -> event.register(ClientRegistries.BLOCK_ENTITY_RENDERER, ModBlocks.CROSS_STITCH_ENTITY.id(), () -> renderer));
        //#else
        modBus.addListener((EntityRenderersEvent.RegisterRenderers event) ->
                event.registerBlockEntityRenderer(ModBlocks.CROSS_STITCH_ENTITY.get(), CrossStitchRenderer::new));
        //#endif
    }
}
