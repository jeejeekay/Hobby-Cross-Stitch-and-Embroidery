package net.igobyjake.hobbycrossstitch.fabric;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.igobyjake.hobbycrossstitch.check.Check;

public class FabricCheck implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        ClientTickEvents.END_CLIENT_TICK.register(minecraft -> Check.tick());
    }
}
