package net.igobyjake.hobbycrossstitch;

import net.igobyjake.hobbycrossstitch.block.ModBlocks;
import net.igobyjake.hobbycrossstitch.client.CrossStitchRenderer;
import net.igobyjake.hobbycrossstitch.client.HoopScreen;
import net.igobyjake.hobbycrossstitch.client.PieceScreen;
import net.igobyjake.hobbycrossstitch.item.FramedCrossStitchItem;
import net.igobyjake.hobbycrossstitch.item.HoopItem;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.eventbus.api.IEventBus;

/** The client-only half: the stitching screen and drawing hung pieces. Never loaded on a dedicated server. */
final class HobbyCrossStitchClient {
    private HobbyCrossStitchClient() {}

    static void init(IEventBus modBus) {
        HoopItem.openScreen = HoopScreen::open;
        FramedCrossStitchItem.openDisplayScreen = PieceScreen::open;
        modBus.addListener(HobbyCrossStitchClient::registerRenderers);
    }

    private static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(ModBlocks.CROSS_STITCH_ENTITY.get(), CrossStitchRenderer::new);
    }
}
