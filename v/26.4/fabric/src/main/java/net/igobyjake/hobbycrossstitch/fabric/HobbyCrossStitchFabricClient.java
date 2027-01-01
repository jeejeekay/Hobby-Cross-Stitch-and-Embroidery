package net.igobyjake.hobbycrossstitch.fabric;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.igobyjake.hobbycrossstitch.block.CrossStitchBlockEntity;
import net.igobyjake.hobbycrossstitch.block.ModBlocks;
import net.igobyjake.hobbycrossstitch.client.ClientSetup;
import net.igobyjake.hobbycrossstitch.client.CrossStitchRenderer;
import net.minecraft.client.core.registries.BuiltInClientRegistries;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.Registry;

/** The client-only half on Fabric. Never loaded on a dedicated server. */
public class HobbyCrossStitchFabricClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        ClientSetup.init();
        FabricPlatform.sender = ClientPlayNetworking::send;
        BlockEntityRendererProvider<CrossStitchBlockEntity, CrossStitchRenderer.State> renderer = CrossStitchRenderer::new;
        Registry.register(BuiltInClientRegistries.BLOCK_ENTITY_RENDERER, ModBlocks.CROSS_STITCH_ENTITY.id(), renderer);
    }
}
