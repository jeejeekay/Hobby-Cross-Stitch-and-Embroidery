package net.igobyjake.hobbycrossstitch.network;

import java.util.Optional;
import net.igobyjake.hobbycrossstitch.HobbyCrossStitch;
import net.igobyjake.hobbycrossstitch.pattern.DisplaySettings;
import net.igobyjake.hobbycrossstitch.pattern.StitchPattern;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.simple.SimpleChannel;

/** What the screens tell the server. Nothing is sent the other way: items and block entities reach clients by themselves. */
public final class ModNetwork {
    private static final String VERSION = "1";
    private static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            new ResourceLocation(HobbyCrossStitch.MOD_ID, "main"), () -> VERSION, VERSION::equals, VERSION::equals);

    private ModNetwork() {}

    public static void register() {
        CHANNEL.registerMessage(0, SaveHoopMessage.class, SaveHoopMessage::write, SaveHoopMessage::new, SaveHoopMessage::handle,
                Optional.of(NetworkDirection.PLAY_TO_SERVER));
        CHANNEL.registerMessage(1, SetDisplayMessage.class, SetDisplayMessage::write, SetDisplayMessage::new, SetDisplayMessage::handle,
                Optional.of(NetworkDirection.PLAY_TO_SERVER));
    }

    /** "This is what the cloth on the hoop in my hand looks like now", and with {@code takeOff} it comes off the hoop too. */
    public static void saveHoop(InteractionHand hand, StitchPattern pattern, boolean round, boolean takeOff) {
        for (SaveHoopMessage part : SaveHoopMessage.split(hand == InteractionHand.MAIN_HAND, pattern, round, takeOff)) CHANNEL.sendToServer(part);
    }

    /** "Frame the piece in my hand like this." */
    public static void setDisplay(InteractionHand hand, DisplaySettings display, boolean round) {
        CHANNEL.sendToServer(new SetDisplayMessage(hand == InteractionHand.MAIN_HAND, display, round));
    }
}
