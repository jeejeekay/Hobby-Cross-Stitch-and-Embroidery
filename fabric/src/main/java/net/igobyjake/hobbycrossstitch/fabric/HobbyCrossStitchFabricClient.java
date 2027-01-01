package net.igobyjake.hobbycrossstitch.fabric;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.igobyjake.hobbycrossstitch.block.ModBlocks;
import net.igobyjake.hobbycrossstitch.client.ClientSetup;
import net.igobyjake.hobbycrossstitch.client.CrossStitchRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderers;
import net.minecraft.network.FriendlyByteBuf;

/** The client-only half on Fabric. Never loaded on a dedicated server. */
public class HobbyCrossStitchFabricClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        ClientSetup.init();
        FabricPlatform.sender = message -> {
            FriendlyByteBuf buffer = PacketByteBufs.create();
            message.write(buffer);
            ClientPlayNetworking.send(message.id(), buffer);
        };
        BlockEntityRenderers.register(ModBlocks.CROSS_STITCH_ENTITY.get(), CrossStitchRenderer::new);
    }
}
