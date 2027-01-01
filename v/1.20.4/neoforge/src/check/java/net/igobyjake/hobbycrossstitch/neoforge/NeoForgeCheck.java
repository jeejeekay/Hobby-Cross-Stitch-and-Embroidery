package net.igobyjake.hobbycrossstitch.neoforge;

import net.igobyjake.hobbycrossstitch.HobbyCrossStitch;
import net.igobyjake.hobbycrossstitch.check.Check;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.event.TickEvent;

@Mod.EventBusSubscriber(modid = HobbyCrossStitch.MOD_ID, value = Dist.CLIENT)
public final class NeoForgeCheck {
    private NeoForgeCheck() {}

    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent event) {
        if (event.phase == TickEvent.Phase.END) Check.tick();
    }
}
