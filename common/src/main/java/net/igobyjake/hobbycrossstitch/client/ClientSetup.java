package net.igobyjake.hobbycrossstitch.client;

import net.igobyjake.hobbycrossstitch.item.FramedCrossStitchItem;
import net.igobyjake.hobbycrossstitch.item.HoopItem;

/** The client-only half: the stitching screen and drawing hung pieces. Never loaded on a dedicated server. */
public final class ClientSetup {
    private ClientSetup() {}

    public static void init() {
        HoopItem.openScreen = HoopScreen::open;
        FramedCrossStitchItem.openDisplayScreen = PieceScreen::open;
    }
}
