package net.igobyjake.hobbycrossstitch.neoforge;

import net.igobyjake.hobbycrossstitch.HobbyCrossStitch;
import net.igobyjake.hobbycrossstitch.check.Check;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

@EventBusSubscriber(modid = HobbyCrossStitch.MOD_ID, value = Dist.CLIENT)
public final class NeoForgeCheck {
    private NeoForgeCheck() {}

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) {
        Check.tick();
    }
}
