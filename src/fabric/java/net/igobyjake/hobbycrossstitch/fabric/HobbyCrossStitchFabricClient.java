package net.igobyjake.hobbycrossstitch.fabric;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
//#if MC < 1.20.5
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.minecraft.network.FriendlyByteBuf;
//#endif
import net.igobyjake.hobbycrossstitch.block.ModBlocks;
import net.igobyjake.hobbycrossstitch.client.ClientSetup;
import net.igobyjake.hobbycrossstitch.client.CrossStitchRenderer;
//#if MC >= 26.4
import net.igobyjake.hobbycrossstitch.block.CrossStitchBlockEntity;
import net.minecraft.client.core.registries.BuiltInClientRegistries;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.Registry;
//#else
import net.minecraft.client.renderer.blockentity.BlockEntityRenderers;
//#endif

/** The client-only half on Fabric. Never loaded on a dedicated server. */
public class HobbyCrossStitchFabricClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        ClientSetup.init();
        //#if MC >= 1.20.5
        FabricPlatform.sender = ClientPlayNetworking::send;
        //#else
        FabricPlatform.sender = message -> {
            FriendlyByteBuf buffer = PacketByteBufs.create();
            message.write(buffer);
            ClientPlayNetworking.send(message.id(), buffer);
        };
        //#endif
        //#if MC >= 26.4
        BlockEntityRendererProvider<CrossStitchBlockEntity, CrossStitchRenderer.State> renderer = CrossStitchRenderer::new;
        Registry.register(BuiltInClientRegistries.BLOCK_ENTITY_RENDERER, ModBlocks.CROSS_STITCH_ENTITY.id(), renderer);
        //#else
        BlockEntityRenderers.register(ModBlocks.CROSS_STITCH_ENTITY.get(), CrossStitchRenderer::new);
        //#endif
    }
}
