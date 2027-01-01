package net.igobyjake.hobbycrossstitch.neoforge;

import net.igobyjake.hobbycrossstitch.HobbyCrossStitch;
import net.igobyjake.hobbycrossstitch.check.Check;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
//#if MC >= 1.20.5
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
//#else
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.event.TickEvent;
//#endif

//#if MC >= 1.20.5
@EventBusSubscriber(modid = HobbyCrossStitch.MOD_ID, value = Dist.CLIENT)
//#else
@Mod.EventBusSubscriber(modid = HobbyCrossStitch.MOD_ID, value = Dist.CLIENT)
//#endif
public final class NeoForgeCheck {
    private NeoForgeCheck() {}

    @SubscribeEvent
    //#if MC >= 1.20.5
    public static void tick(ClientTickEvent.Post event) {
        Check.tick();
    }
    //#else
    public static void tick(TickEvent.ClientTickEvent event) {
        if (event.phase == TickEvent.Phase.END) Check.tick();
    }
    //#endif
}
