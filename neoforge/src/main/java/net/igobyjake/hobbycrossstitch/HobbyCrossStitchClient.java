package net.igobyjake.hobbycrossstitch;

import net.igobyjake.hobbycrossstitch.block.ModBlocks;
import net.igobyjake.hobbycrossstitch.client.CrossStitchRenderer;
import net.igobyjake.hobbycrossstitch.client.HoopScreen;
import net.igobyjake.hobbycrossstitch.client.PieceScreen;
import net.igobyjake.hobbycrossstitch.item.FramedCrossStitchItem;
import net.igobyjake.hobbycrossstitch.item.HoopItem;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

/** The client-only half: the stitching screen and drawing hung pieces. Never loaded on a dedicated server. */
@Mod(value = HobbyCrossStitch.MOD_ID, dist = Dist.CLIENT)
public class HobbyCrossStitchClient {
    public HobbyCrossStitchClient(IEventBus modBus) {
        HoopItem.openScreen = HoopScreen::open;
        FramedCrossStitchItem.openDisplayScreen = PieceScreen::open;
        modBus.addListener(HobbyCrossStitchClient::registerRenderers);
        if (System.getProperty("lcs.selftest") != null) net.igobyjake.hobbycrossstitch.client.SelfTest.register();
    }

    private static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(ModBlocks.CROSS_STITCH_ENTITY.get(), CrossStitchRenderer::new);
    }
}
