package net.igobyjake.hobbycrossstitch.network;

import net.igobyjake.hobbycrossstitch.pattern.DisplaySettings;
import net.igobyjake.hobbycrossstitch.pattern.StitchPattern;
import net.igobyjake.hobbycrossstitch.platform.Platform;
import net.minecraft.world.InteractionHand;

/** What the screens tell the server. */
public final class ModNetwork {
    private ModNetwork() {}

    /** "This is what the cloth on the hoop in my hand looks like now", and with {@code takeOff} it comes off the hoop too. */
    public static void saveHoop(InteractionHand hand, StitchPattern pattern, boolean round, boolean takeOff) {
        for (SaveHoopMessage part : SaveHoopMessage.split(hand == InteractionHand.MAIN_HAND, pattern, round, takeOff)) Platform.INSTANCE.sendToServer(part);
    }

    /** "Frame the piece in my hand like this." */
    public static void setDisplay(InteractionHand hand, DisplaySettings display, boolean round) {
        Platform.INSTANCE.sendToServer(new SetDisplayMessage(hand == InteractionHand.MAIN_HAND, display, round));
    }
}
